// VMshader injetor - ETAPA 1 a 4.
// 1: biblioteca carregada (log). 2: acha libvulkan.so. 2.5: le active_shaders.json.
// 3: intercepta de verdade todo quadro apresentado (dlsym -> vkGet*ProcAddr -> vkQueuePresentKHR).
// 4 (nova): desenha o qUINT_ssr em cima de cada quadro de verdade. Essa e a parte mais arriscada e menos
// testada do projeto - foi escrita sem compilar nem rodar num aparelho. Se o jogo travar ao abrir ou a
// tela ficar preta/com lixo, e aqui que mais provavelmente esta o bug (troca de layout de imagem errada,
// sincronizacao errada). O jogo nao deveria travar permanentemente: desinstalar e reinstalar sem o patch
// resolve.
//
// Ver o resultado: adb logcat -s VMshaderInject, OU abra, com qualquer app de arquivos, o arquivo
// /sdcard/VMshader/debug.log (ou Android/data/<pacote do Roblox>/files/vmshader_debug.log, se aquele
// não puder ser criado) - não precisa de adb nem de app de log pra ver esse arquivo.
#include <android/log.h>
#include <dlfcn.h>
#include <unistd.h>
#include <cstdio>
#include <cstdarg>
#include <cstring>
#include <string>
#include <atomic>
#include <pthread.h>
#include <ctime>

#include <link.h>
#include <elf.h>
#include <sys/mman.h>
#include <sys/stat.h>

#include <vulkan/vulkan.h>
#include <jni.h>

#ifdef VMSHADER_HAS_SHADERC
#include <shaderc/shaderc.h>
#endif

#define TAG "VMshaderInject"

// v45: além do logcat (que precisa de adb ou um app de log), grava tudo num arquivo de texto simples -
// pra dar pra olhar sem ferramenta nenhuma, só abrindo o arquivo num gerenciador de arquivos qualquer.
// Tenta primeiro a pasta pública /sdcard/VMshader (precisa da permissão "Acesso a todos os arquivos",
// mas essa é do app VMshader, não do Roblox/Umesat - pode não ter); se não der, cai pra uma pasta que o
// PRÓPRIO Roblox sempre tem acesso, sem pedir nada: Android/data/<pacote do Roblox>/files/.
static FILE* g_logFile = nullptr;
static bool g_logFileTried = false;

static FILE* open_log_file() {
    if (g_logFileTried) return g_logFile;
    g_logFileTried = true;
    mkdir("/sdcard/VMshader", 0777);
    g_logFile = fopen("/sdcard/VMshader/debug.log", "a");
    if (g_logFile) return g_logFile;

    char cmdline[256] = {0};
    FILE* f = fopen("/proc/self/cmdline", "r");
    if (f) { size_t n = fread(cmdline, 1, sizeof(cmdline) - 1, f); cmdline[n] = 0; fclose(f); }
    if (cmdline[0]) {
        char dir[320], path[384];
        snprintf(dir, sizeof(dir), "/sdcard/Android/data/%s/files", cmdline);
        mkdir(dir, 0777);
        snprintf(path, sizeof(path), "%s/vmshader_debug.log", dir);
        g_logFile = fopen(path, "a");
    }
    return g_logFile;
}

static void vmlog(const char* fmt, ...) {
    va_list args;
    va_start(args, fmt);
    __android_log_vprint(ANDROID_LOG_INFO, TAG, fmt, args);
    va_end(args);

    FILE* f = open_log_file();
    if (f) {
        va_start(args, fmt);
        vfprintf(f, fmt, args);
        va_end(args);
        fputc('\n', f);
        fflush(f);
    }
}
#define LOG(...) vmlog(__VA_ARGS__)

// ============================================================================================
// Utilidades da etapa 1/2
// ============================================================================================
static std::string processName() {
    char buf[256] = {0};
    FILE* f = fopen("/proc/self/cmdline", "r");
    if (f) { size_t n = fread(buf, 1, sizeof(buf) - 1, f); buf[n] = 0; fclose(f); }
    return buf;
}

// ============================================================================================
// Motor de hook por GOT (Global Offset Table), arm64 - ver etapa 3 anterior, sem mudanças.
// ============================================================================================
namespace got {

struct Target { const char* symbol; void* replacement; void** original_out; };

static bool protect_rw(void* addr) {
    long page = sysconf(_SC_PAGESIZE);
    void* page_start = (void*)((uintptr_t)addr & ~(uintptr_t)(page - 1));
    return mprotect(page_start, page, PROT_READ | PROT_WRITE) == 0;
}

struct WalkCtx { const Target* targets; size_t count; const char* skip_pathname; };

using Rela = ElfW(Rela);
using Sym = ElfW(Sym);
using Dyn = ElfW(Dyn);
#if defined(__LP64__)
#define R_SYM(info) ELF64_R_SYM(info)
#else
#define R_SYM(info) ELF32_R_SYM(info)
#endif

static int visit(struct dl_phdr_info* info, size_t, void* data) {
    auto* ctx = reinterpret_cast<WalkCtx*>(data);
    if (!info->dlpi_name || info->dlpi_name[0] == '\0') return 0;
    if (ctx->skip_pathname && strstr(info->dlpi_name, ctx->skip_pathname)) return 0;

    const Dyn* dyn = nullptr;
    for (int i = 0; i < info->dlpi_phnum; i++) {
        if (info->dlpi_phdr[i].p_type == PT_DYNAMIC) {
            dyn = reinterpret_cast<const Dyn*>(info->dlpi_addr + info->dlpi_phdr[i].p_vaddr);
            break;
        }
    }
    if (!dyn) return 0;

    const char* strtab = nullptr;
    const Sym* symtab = nullptr;
    const Rela* jmprel = nullptr;
    const Rela* reldyn = nullptr;
    size_t jmprel_cnt = 0, reldyn_cnt = 0;

    for (const Dyn* d = dyn; d->d_tag != DT_NULL; d++) {
        switch (d->d_tag) {
            case DT_STRTAB: strtab = reinterpret_cast<const char*>(info->dlpi_addr + d->d_un.d_ptr); break;
            case DT_SYMTAB: symtab = reinterpret_cast<const Sym*>(info->dlpi_addr + d->d_un.d_ptr); break;
            case DT_JMPREL: jmprel = reinterpret_cast<const Rela*>(info->dlpi_addr + d->d_un.d_ptr); break;
            case DT_PLTRELSZ: jmprel_cnt = d->d_un.d_val / sizeof(Rela); break;
#if defined(__LP64__)
            case DT_RELA: reldyn = reinterpret_cast<const Rela*>(info->dlpi_addr + d->d_un.d_ptr); break;
            case DT_RELASZ: reldyn_cnt = d->d_un.d_val / sizeof(Rela); break;
#else
            case DT_REL: reldyn = reinterpret_cast<const Rela*>(info->dlpi_addr + d->d_un.d_ptr); break;
            case DT_RELSZ: reldyn_cnt = d->d_un.d_val / sizeof(Rela); break;
#endif
            default: break;
        }
    }
    if (!strtab || !symtab) return 0;

    auto patch_table = [&](const Rela* table, size_t cnt) {
        if (!table) return;
        for (size_t i = 0; i < cnt; i++) {
            uint32_t symIdx = R_SYM(table[i].r_info);
            if (symtab[symIdx].st_name == 0) continue;
            const char* name = strtab + symtab[symIdx].st_name;
            for (size_t t = 0; t < ctx->count; t++) {
                if (strcmp(name, ctx->targets[t].symbol) != 0) continue;
                void** got_entry = reinterpret_cast<void**>(info->dlpi_addr + table[i].r_offset);
                if (*got_entry == ctx->targets[t].replacement) continue;
                if (ctx->targets[t].original_out && *ctx->targets[t].original_out == nullptr) {
                    *ctx->targets[t].original_out = *got_entry;
                }
                if (protect_rw(got_entry)) {
                    *got_entry = ctx->targets[t].replacement;
                    LOG("  [got] %s: %s -> trocado (modulo %s)", name, ctx->targets[t].symbol, info->dlpi_name);
                }
            }
        }
    };
    patch_table(jmprel, jmprel_cnt);
    patch_table(reldyn, reldyn_cnt);
    return 0;
}

static void hook_all_modules(const Target* targets, size_t count) {
    WalkCtx ctx{targets, count, "libvmshader_inject.so"};
    dl_iterate_phdr(visit, &ctx);
}

} // namespace got

// ============================================================================================
// Estado capturado: dlsym -> vkGet*ProcAddr -> vkCreateInstance/vkCreateDevice/vkCreateSwapchainKHR/
// vkGetSwapchainImagesKHR/vkQueuePresentKHR
// ============================================================================================
using PFN_dlsym_t = void* (*)(void*, const char*);

static void* g_real_dlsym = nullptr;
static void* g_real_getInstanceProcAddr = nullptr;
static void* g_real_getDeviceProcAddr = nullptr;
static void* g_real_queuePresentKHR = nullptr;
static void* g_real_createInstance = nullptr;
static void* g_real_createDevice = nullptr;
static void* g_real_createSwapchainKHR = nullptr;
static void* g_real_getSwapchainImagesKHR = nullptr;
static std::atomic<long> g_frame_count{0};

static VkInstance g_instance = VK_NULL_HANDLE;
static VkPhysicalDevice g_physicalDevice = VK_NULL_HANDLE;
static VkDevice g_device = VK_NULL_HANDLE;

struct SwapchainInfo {
    VkSwapchainKHR handle = VK_NULL_HANDLE;
    VkFormat format = VK_FORMAT_UNDEFINED;
    VkExtent2D extent{0, 0};
    static const uint32_t MAX_IMAGES = 8;
    uint32_t imageCount = 0;
    VkImage images[MAX_IMAGES]{};
    VkImageView imageViews[MAX_IMAGES]{};
    VkFramebuffer framebuffers[MAX_IMAGES]{};
};
static SwapchainInfo g_sc; // simplificação: 1 janela de jogo, 1 swapchain de cada vez

struct VkFns {
    PFN_vkGetPhysicalDeviceMemoryProperties GetPhysicalDeviceMemoryProperties = nullptr;
    PFN_vkCreateImage CreateImage = nullptr;
    PFN_vkGetImageMemoryRequirements GetImageMemoryRequirements = nullptr;
    PFN_vkAllocateMemory AllocateMemory = nullptr;
    PFN_vkBindImageMemory BindImageMemory = nullptr;
    PFN_vkCreateImageView CreateImageView = nullptr;
    PFN_vkCreateSampler CreateSampler = nullptr;
    PFN_vkCreateShaderModule CreateShaderModule = nullptr;
    PFN_vkCreateDescriptorSetLayout CreateDescriptorSetLayout = nullptr;
    PFN_vkCreateDescriptorPool CreateDescriptorPool = nullptr;
    PFN_vkAllocateDescriptorSets AllocateDescriptorSets = nullptr;
    PFN_vkUpdateDescriptorSets UpdateDescriptorSets = nullptr;
    PFN_vkCreateRenderPass CreateRenderPass = nullptr;
    PFN_vkCreateFramebuffer CreateFramebuffer = nullptr;
    PFN_vkCreatePipelineLayout CreatePipelineLayout = nullptr;
    PFN_vkCreateGraphicsPipelines CreateGraphicsPipelines = nullptr;
    PFN_vkCreateCommandPool CreateCommandPool = nullptr;
    PFN_vkAllocateCommandBuffers AllocateCommandBuffers = nullptr;
    PFN_vkBeginCommandBuffer BeginCommandBuffer = nullptr;
    PFN_vkCmdPipelineBarrier CmdPipelineBarrier = nullptr;
    PFN_vkCmdCopyImage CmdCopyImage = nullptr;
    PFN_vkCmdBeginRenderPass CmdBeginRenderPass = nullptr;
    PFN_vkCmdBindPipeline CmdBindPipeline = nullptr;
    PFN_vkCmdBindDescriptorSets CmdBindDescriptorSets = nullptr;
    PFN_vkCmdPushConstants CmdPushConstants = nullptr;
    PFN_vkCmdSetViewport CmdSetViewport = nullptr;
    PFN_vkCmdSetScissor CmdSetScissor = nullptr;
    PFN_vkCmdDraw CmdDraw = nullptr;
    PFN_vkCmdEndRenderPass CmdEndRenderPass = nullptr;
    PFN_vkEndCommandBuffer EndCommandBuffer = nullptr;
    PFN_vkQueueSubmit QueueSubmit = nullptr;
    PFN_vkCreateSemaphore CreateSemaphore = nullptr;
    PFN_vkResetCommandBuffer ResetCommandBuffer = nullptr;
};
static VkFns vk;
static bool g_vk_fns_ready = false;

static void resolve_device_fns() {
    auto gdpa = reinterpret_cast<PFN_vkGetDeviceProcAddr>(g_real_getDeviceProcAddr);
    auto gipa = reinterpret_cast<PFN_vkGetInstanceProcAddr>(g_real_getInstanceProcAddr);
    if (!gdpa || !gipa || !g_instance) {
        LOG("etapa 4: faltou vkGetDeviceProcAddr/vkGetInstanceProcAddr/VkInstance - não dá pra resolver as funções");
        return;
    }
#define GETD(name) vk.name = reinterpret_cast<PFN_vk##name>(gdpa(g_device, "vk" #name))
    GETD(CreateImage); GETD(GetImageMemoryRequirements); GETD(AllocateMemory); GETD(BindImageMemory);
    GETD(CreateImageView); GETD(CreateSampler); GETD(CreateShaderModule);
    GETD(CreateDescriptorSetLayout); GETD(CreateDescriptorPool); GETD(AllocateDescriptorSets); GETD(UpdateDescriptorSets);
    GETD(CreateRenderPass); GETD(CreateFramebuffer); GETD(CreatePipelineLayout); GETD(CreateGraphicsPipelines);
    GETD(CreateCommandPool); GETD(AllocateCommandBuffers); GETD(BeginCommandBuffer);
    GETD(CmdPipelineBarrier); GETD(CmdCopyImage); GETD(CmdBeginRenderPass); GETD(CmdBindPipeline);
    GETD(CmdBindDescriptorSets); GETD(CmdPushConstants); GETD(CmdSetViewport); GETD(CmdSetScissor); GETD(CmdDraw);
    GETD(CmdEndRenderPass); GETD(EndCommandBuffer); GETD(QueueSubmit); GETD(CreateSemaphore); GETD(ResetCommandBuffer);
#undef GETD
    vk.GetPhysicalDeviceMemoryProperties = reinterpret_cast<PFN_vkGetPhysicalDeviceMemoryProperties>(
        gipa(g_instance, "vkGetPhysicalDeviceMemoryProperties"));

    g_vk_fns_ready = vk.CreateImage && vk.AllocateMemory && vk.CreateGraphicsPipelines && vk.QueueSubmit &&
                     vk.GetPhysicalDeviceMemoryProperties && vk.CreateRenderPass && vk.CreateShaderModule;
    LOG("etapa 4: %s", g_vk_fns_ready ? "funções do Vulkan resolvidas" : "FALTOU resolver alguma função - efeito não vai aparecer");
}

// ---- vkCreateInstance / vkCreateDevice / vkCreateSwapchainKHR / vkGetSwapchainImagesKHR (captura, sem mudar comportamento) ----
static VkResult fake_vkCreateInstance(const VkInstanceCreateInfo* pCreateInfo, const VkAllocationCallbacks* pAllocator, VkInstance* pInstance) {
    auto real = reinterpret_cast<PFN_vkCreateInstance>(g_real_createInstance);
    VkResult r = real ? real(pCreateInfo, pAllocator, pInstance) : VK_ERROR_INITIALIZATION_FAILED;
    if (r == VK_SUCCESS && pInstance && !g_instance) {
        g_instance = *pInstance;
        LOG("etapa 4: VkInstance capturado (%p)", (void*)g_instance);
    }
    return r;
}

static VkResult fake_vkCreateDevice(VkPhysicalDevice physicalDevice, const VkDeviceCreateInfo* pCreateInfo,
                                     const VkAllocationCallbacks* pAllocator, VkDevice* pDevice) {
    auto real = reinterpret_cast<PFN_vkCreateDevice>(g_real_createDevice);
    VkResult r = real ? real(physicalDevice, pCreateInfo, pAllocator, pDevice) : VK_ERROR_INITIALIZATION_FAILED;
    if (r == VK_SUCCESS && pDevice && !g_device) {
        g_physicalDevice = physicalDevice;
        g_device = *pDevice;
        LOG("etapa 4: VkDevice capturado (%p)", (void*)g_device);
        if (!g_real_getDeviceProcAddr) {
            auto gipa = reinterpret_cast<PFN_vkGetInstanceProcAddr>(g_real_getInstanceProcAddr);
            if (gipa && g_instance) {
                g_real_getDeviceProcAddr = reinterpret_cast<void*>(gipa(g_instance, "vkGetDeviceProcAddr"));
            }
        }
        resolve_device_fns();
    }
    return r;
}

static VkResult fake_vkCreateSwapchainKHR(VkDevice device, const VkSwapchainCreateInfoKHR* pCreateInfo,
                                           const VkAllocationCallbacks* pAllocator, VkSwapchainKHR* pSwapchain) {
    auto real = reinterpret_cast<PFN_vkCreateSwapchainKHR>(g_real_createSwapchainKHR);
    VkResult r = real ? real(device, pCreateInfo, pAllocator, pSwapchain) : VK_ERROR_INITIALIZATION_FAILED;
    if (r == VK_SUCCESS && pSwapchain && pCreateInfo) {
        g_sc = SwapchainInfo{};
        g_sc.handle = *pSwapchain;
        g_sc.format = pCreateInfo->imageFormat;
        g_sc.extent = pCreateInfo->imageExtent;
        LOG("etapa 4: swapchain criado - formato=%d %ux%u", (int)g_sc.format, g_sc.extent.width, g_sc.extent.height);
    }
    return r;
}

// A fila usada pra apresentar pode não ser da família 0 (varia por GPU/driver) - capturamos a família de
// toda fila que o jogo pedir, pra usar a família CERTA ao criar nosso command pool (em vez de chutar 0).
static void* g_real_getDeviceQueue = nullptr;
static void* g_real_getDeviceQueue2 = nullptr;
static VkQueue g_capturedQueues[16]{};
static uint32_t g_capturedQueueFamilies[16]{};
static int g_capturedQueueCount = 0;

static void note_queue(VkQueue q, uint32_t family) {
    if (!q || g_capturedQueueCount >= 16) return;
    for (int i = 0; i < g_capturedQueueCount; i++) if (g_capturedQueues[i] == q) return;
    g_capturedQueues[g_capturedQueueCount] = q;
    g_capturedQueueFamilies[g_capturedQueueCount] = family;
    g_capturedQueueCount++;
    LOG("etapa 4: fila capturada (família %u)", family);
}

static uint32_t family_for_queue(VkQueue q) {
    for (int i = 0; i < g_capturedQueueCount; i++) if (g_capturedQueues[i] == q) return g_capturedQueueFamilies[i];
    LOG("etapa 4: não achei a família da fila de present - usando 0 (pode estar errado nesta GPU)");
    return 0;
}

static void fake_vkGetDeviceQueue(VkDevice device, uint32_t queueFamilyIndex, uint32_t queueIndex, VkQueue* pQueue) {
    auto real = reinterpret_cast<PFN_vkGetDeviceQueue>(g_real_getDeviceQueue);
    if (real) real(device, queueFamilyIndex, queueIndex, pQueue);
    if (pQueue) note_queue(*pQueue, queueFamilyIndex);
}

static void fake_vkGetDeviceQueue2(VkDevice device, const VkDeviceQueueInfo2* pInfo, VkQueue* pQueue) {
    auto real = reinterpret_cast<PFN_vkGetDeviceQueue2>(g_real_getDeviceQueue2);
    if (real) real(device, pInfo, pQueue);
    if (pQueue && pInfo) note_queue(*pQueue, pInfo->queueFamilyIndex);
}

static VkResult fake_vkGetSwapchainImagesKHR(VkDevice device, VkSwapchainKHR swapchain,
                                              uint32_t* pSwapchainImageCount, VkImage* pSwapchainImages) {
    auto real = reinterpret_cast<PFN_vkGetSwapchainImagesKHR>(g_real_getSwapchainImagesKHR);
    VkResult r = real ? real(device, swapchain, pSwapchainImageCount, pSwapchainImages) : VK_ERROR_INITIALIZATION_FAILED;
    if (r == VK_SUCCESS && pSwapchainImages && pSwapchainImageCount && swapchain == g_sc.handle) {
        uint32_t n = *pSwapchainImageCount;
        if (n > SwapchainInfo::MAX_IMAGES) n = SwapchainInfo::MAX_IMAGES;
        g_sc.imageCount = n;
        for (uint32_t i = 0; i < n; i++) g_sc.images[i] = pSwapchainImages[i];
        LOG("etapa 4: %u imagens do swapchain capturadas", n);
    }
    return r;
}

// ============================================================================================
// Etapa 4: recursos de desenho (criados preguiçosamente, uma vez, na primeira vez que tudo que precisa
// já foi capturado). Se qualquer passo falhar, g_draw_failed vira true e o jogo só recebe passthrough
// pra sempre - nunca trava por causa disso.
// ============================================================================================
static std::atomic<bool> g_draw_ready{false};
static std::atomic<bool> g_draw_failed{false};
static std::atomic<bool> g_draw_building{false};

static VkShaderModule g_vsModule = VK_NULL_HANDLE, g_fsModule = VK_NULL_HANDLE;
static VkImage g_sceneImage = VK_NULL_HANDLE;
static VkDeviceMemory g_sceneMemory = VK_NULL_HANDLE;
static VkImageView g_sceneView = VK_NULL_HANDLE;
static VkSampler g_sampler = VK_NULL_HANDLE;
static VkDescriptorSetLayout g_descLayout = VK_NULL_HANDLE;
static VkDescriptorPool g_descPool = VK_NULL_HANDLE;
static VkDescriptorSet g_descSet = VK_NULL_HANDLE;
static VkRenderPass g_renderPass = VK_NULL_HANDLE;
static VkPipelineLayout g_pipelineLayout = VK_NULL_HANDLE;
static VkPipeline g_pipeline = VK_NULL_HANDLE;
static VkCommandPool g_cmdPool = VK_NULL_HANDLE;
static VkCommandBuffer g_cmdBuf = VK_NULL_HANDLE;
static VkSemaphore g_renderDoneSem = VK_NULL_HANDLE;

struct Params { float uResolution[2]; float uTime; float Forca; float Alcance; float Brilho; };
static Params g_params{{0, 0}, 0, 0.45f, 0.4f, 0.5f};

static const char* VERT_SRC =
    "#version 450\n"
    "layout(location = 0) out vec2 vTexCoord;\n"
    "void main() {\n"
    "    vec2 p = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);\n"
    "    vTexCoord = p;\n"
    "    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);\n"
    "}\n";

/**
 * v42: embutido direto aqui (igual a shaderpacks/Efeitos/qUINT_ssr.frag, mantidos em sincronia) - não
 * depende mais do VMshader (app separado) escrever nada em disco. Primeiras linhas do main() desenham a
 * "janela flutuante" como uma bolinha no canto superior direito, por cima do próprio quadro do Roblox:
 * verde = ligado, vermelho = desligado/fraco. É só um indicador (não precisa de nenhuma View do Android);
 * quem controla de verdade é o volume do aparelho (ver volume_control_thread), que sobe e desce a Força.
 */
static const char* QUINT_SSR_SRC =
    "#version 450\n"
    "layout(set = 0, binding = 0) uniform sampler2D uSceneTex;\n"
    "layout(push_constant) uniform Params {\n"
    "    vec2 uResolution;\n"
    "    float uTime;\n"
    "    float Forca;\n"
    "    float Alcance;\n"
    "    float Brilho;\n"
    "} u;\n"
    "layout(location = 0) in vec2 vTexCoord;\n"
    "layout(location = 0) out vec4 fragColor;\n"
    "void main() {\n"
    "    vec2 uv = vTexCoord;\n"
    "    vec3 c = texture(uSceneTex, uv).rgb;\n"
    "\n"
    "    // janela flutuante dentro do jogo: um paineizinho no canto superior direito (barra de titulo +\n"
    "    // corpo com uma barra mostrando a forca do qUINT_ssr + bolinha de status), desenhado pelo\n"
    "    // proprio shader - sem Views do Android, sem overlay de outro app.\n"
    "    vec2 panelSize = vec2(96.0, 54.0);\n"
    "    vec2 panelMin = u.uResolution - panelSize - vec2(10.0, 10.0);\n"
    "    vec2 panelMax = u.uResolution - vec2(10.0, 10.0);\n"
    "    vec2 p = gl_FragCoord.xy;\n"
    "    if (p.x >= panelMin.x && p.x <= panelMax.x && p.y >= panelMin.y && p.y <= panelMax.y) {\n"
    "        vec2 local = p - panelMin;\n"
    "        vec3 titleBar = vec3(0.16, 0.45, 0.85);\n"
    "        vec3 body = vec3(0.09, 0.12, 0.18);\n"
    "        vec3 col = local.y < 14.0 ? titleBar : body;\n"
    "\n"
    "        float barX0 = 10.0, barX1 = panelSize.x - 10.0, barY0 = 24.0, barY1 = 34.0;\n"
    "        if (local.x >= barX0 && local.x <= barX1 && local.y >= barY0 && local.y <= barY1) {\n"
    "            float filled = (local.x - barX0) / (barX1 - barX0);\n"
    "            vec3 track = vec3(0.25, 0.27, 0.32);\n"
    "            vec3 fill = mix(vec3(0.75, 0.2, 0.2), vec3(0.25, 0.85, 0.35), u.Forca);\n"
    "            col = filled <= u.Forca ? fill : track;\n"
    "        }\n"
    "\n"
    "        vec2 dotCenter = vec2(panelSize.x - 10.0, 7.0);\n"
    "        if (length(local - dotCenter) < 4.0) {\n"
    "            col = u.Forca > 0.001 ? vec3(0.25, 0.85, 0.35) : vec3(0.75, 0.2, 0.2);\n"
    "        }\n"
    "\n"
    "        float border = (local.x < 2.0 || local.x > panelSize.x - 2.0 || local.y < 2.0 || local.y > panelSize.y - 2.0) ? 1.0 : 0.0;\n"
    "        col = mix(col, vec3(1.0), border * 0.5);\n"
    "\n"
    "        fragColor = vec4(mix(c, col, 0.85), 1.0);\n"
    "        return;\n"
    "    }\n"
    "\n"
    "    float horizonte = 1.0 - u.Alcance;\n"
    "    float mask = smoothstep(horizonte - 0.015, horizonte, uv.y);\n"
    "    if (mask <= 0.001 || u.Forca <= 0.001) { fragColor = vec4(c, 1.0); return; }\n"
    "\n"
    "    float profundidade = clamp((uv.y - horizonte) / max(u.Alcance, 1e-4), 0.0, 1.0);\n"
    "    vec2 texel = 1.0 / u.uResolution;\n"
    "    vec2 reflUv = vec2(uv.x, clamp(horizonte - (uv.y - horizonte), 0.0, horizonte));\n"
    "\n"
    "    float spread = mix(0.5, 6.0, profundidade) * mix(2.0, 0.4, u.Brilho);\n"
    "    vec3 refl = vec3(0.0);\n"
    "    float wsum = 0.0;\n"
    "    for (int i = -2; i <= 2; i++) {\n"
    "        for (int j = -1; j <= 1; j++) {\n"
    "            vec2 o = vec2(float(j) * texel.x, float(i) * texel.y) * spread;\n"
    "            vec2 ruv = clamp(reflUv + o, vec2(0.0), vec2(1.0));\n"
    "            float w = 1.0 - (abs(float(i)) + abs(float(j))) * 0.12;\n"
    "            refl += texture(uSceneTex, ruv).rgb * w;\n"
    "            wsum += w;\n"
    "        }\n"
    "    }\n"
    "    refl /= wsum;\n"
    "    refl *= mix(0.95, 0.65, profundidade);\n"
    "\n"
    "    float forcaFinal = u.Forca * mask * mix(1.0, 0.6, profundidade);\n"
    "    vec3 outc = mix(c, refl, forcaFinal);\n"
    "    fragColor = vec4(clamp(outc, 0.0, 1.0), 1.0);\n"
    "}\n";

#ifdef VMSHADER_HAS_SHADERC
static bool compile_spv(const char* name, const std::string& src, shaderc_shader_kind kind, std::string& outBytes) {
    shaderc_compiler_t compiler = shaderc_compiler_initialize();
    shaderc_compile_options_t options = shaderc_compile_options_initialize();
    shaderc_compile_options_set_target_env(options, shaderc_target_env_vulkan, shaderc_env_version_vulkan_1_1);
    shaderc_compilation_result_t result = shaderc_compile_into_spv(compiler, src.c_str(), src.size(), kind, name, "main", options);
    bool ok = shaderc_result_get_compilation_status(result) == shaderc_compilation_status_success;
    if (ok) outBytes.assign(shaderc_result_get_bytes(result), shaderc_result_get_length(result));
    else LOG("etapa 4: shaderc falhou em %s:\n%s", name, shaderc_result_get_error_message(result));
    shaderc_result_release(result);
    shaderc_compile_options_release(options);
    shaderc_compiler_release(compiler);
    return ok;
}
#endif

static uint32_t find_memory_type(uint32_t typeBits, VkMemoryPropertyFlags props) {
    VkPhysicalDeviceMemoryProperties mp{};
    vk.GetPhysicalDeviceMemoryProperties(g_physicalDevice, &mp);
    for (uint32_t i = 0; i < mp.memoryTypeCount; i++) {
        if ((typeBits & (1u << i)) && (mp.memoryTypes[i].propertyFlags & props) == props) return i;
    }
    return UINT32_MAX;
}

#define VKCHECK(call, what) do { VkResult _r = (call); if (_r != VK_SUCCESS) { \
    LOG("etapa 4: FALHOU em %s (VkResult=%d) - desenho desativado, jogo continua normal", what, (int)_r); \
    g_draw_failed = true; return; } } while (0)

/** Cria TUDO (imagem de cópia, sampler, descriptor, render pass, framebuffers, pipeline, command buffer,
 *  semáforo) uma única vez. Só roda quando já temos device + swapchain + imagens + o GLSL do qUINT_ssr. */
static void build_draw_resources(VkQueue presentQueue) {
    if (g_draw_ready || g_draw_failed) return;
    if (!g_vk_fns_ready || !g_device || g_sc.imageCount == 0 || g_sc.format == VK_FORMAT_UNDEFINED) return;

    const std::string fragSrc = QUINT_SSR_SRC;   // embutido na biblioteca - não depende mais do VMshader (app separado)

#ifndef VMSHADER_HAS_SHADERC
    LOG("etapa 4: shaderc não foi ligado neste build - não dá pra desenhar (ver aviso do CMake)");
    g_draw_failed = true;
    return;
#else
    std::string vsSpv, fsSpv;
    if (!compile_spv("vmshader.vert", VERT_SRC, shaderc_glsl_vertex_shader, vsSpv)) { g_draw_failed = true; return; }
    if (!compile_spv("qUINT_ssr.frag", fragSrc, shaderc_glsl_fragment_shader, fsSpv)) { g_draw_failed = true; return; }
    LOG("etapa 4: vertex e fragment compilados (%zu + %zu bytes) - montando os recursos do Vulkan...",
        vsSpv.size(), fsSpv.size());

    VkShaderModuleCreateInfo vsmci{VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO};
    vsmci.codeSize = vsSpv.size();
    vsmci.pCode = reinterpret_cast<const uint32_t*>(vsSpv.data());
    VKCHECK(vk.CreateShaderModule(g_device, &vsmci, nullptr, &g_vsModule), "CreateShaderModule(vert)");
    VkShaderModuleCreateInfo fsmci{VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO};
    fsmci.codeSize = fsSpv.size();
    fsmci.pCode = reinterpret_cast<const uint32_t*>(fsSpv.data());
    VKCHECK(vk.CreateShaderModule(g_device, &fsmci, nullptr, &g_fsModule), "CreateShaderModule(frag)");

    // imagem própria (cópia da cena atual) pra poder ler como textura no shader
    VkImageCreateInfo ici{VK_STRUCTURE_TYPE_IMAGE_CREATE_INFO};
    ici.imageType = VK_IMAGE_TYPE_2D;
    ici.format = g_sc.format;
    ici.extent = {g_sc.extent.width, g_sc.extent.height, 1};
    ici.mipLevels = 1;
    ici.arrayLayers = 1;
    ici.samples = VK_SAMPLE_COUNT_1_BIT;
    ici.tiling = VK_IMAGE_TILING_OPTIMAL;
    ici.usage = VK_IMAGE_USAGE_SAMPLED_BIT | VK_IMAGE_USAGE_TRANSFER_DST_BIT;
    ici.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
    ici.sharingMode = VK_SHARING_MODE_EXCLUSIVE;
    VKCHECK(vk.CreateImage(g_device, &ici, nullptr, &g_sceneImage), "CreateImage(scene)");

    VkMemoryRequirements mreq{};
    vk.GetImageMemoryRequirements(g_device, g_sceneImage, &mreq);
    uint32_t memType = find_memory_type(mreq.memoryTypeBits, VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
    if (memType == UINT32_MAX) { LOG("etapa 4: não achei tipo de memória pra imagem de cena"); g_draw_failed = true; return; }
    VkMemoryAllocateInfo mai{VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO};
    mai.allocationSize = mreq.size;
    mai.memoryTypeIndex = memType;
    VKCHECK(vk.AllocateMemory(g_device, &mai, nullptr, &g_sceneMemory), "AllocateMemory(scene)");
    VKCHECK(vk.BindImageMemory(g_device, g_sceneImage, g_sceneMemory, 0), "BindImageMemory(scene)");

    VkImageViewCreateInfo sceneViewCi{VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO};
    sceneViewCi.image = g_sceneImage;
    sceneViewCi.viewType = VK_IMAGE_VIEW_TYPE_2D;
    sceneViewCi.format = g_sc.format;
    sceneViewCi.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};
    VKCHECK(vk.CreateImageView(g_device, &sceneViewCi, nullptr, &g_sceneView), "CreateImageView(scene)");

    VkSamplerCreateInfo sci{VK_STRUCTURE_TYPE_SAMPLER_CREATE_INFO};
    sci.magFilter = VK_FILTER_LINEAR;
    sci.minFilter = VK_FILTER_LINEAR;
    sci.addressModeU = VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
    sci.addressModeV = VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
    sci.addressModeW = VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
    sci.maxLod = 1.0f;
    VKCHECK(vk.CreateSampler(g_device, &sci, nullptr, &g_sampler), "CreateSampler");

    VkDescriptorSetLayoutBinding dslb{};
    dslb.binding = 0;
    dslb.descriptorType = VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
    dslb.descriptorCount = 1;
    dslb.stageFlags = VK_SHADER_STAGE_FRAGMENT_BIT;
    VkDescriptorSetLayoutCreateInfo dslci{VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO};
    dslci.bindingCount = 1;
    dslci.pBindings = &dslb;
    VKCHECK(vk.CreateDescriptorSetLayout(g_device, &dslci, nullptr, &g_descLayout), "CreateDescriptorSetLayout");

    VkDescriptorPoolSize dps{VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER, 1};
    VkDescriptorPoolCreateInfo dpci{VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO};
    dpci.maxSets = 1;
    dpci.poolSizeCount = 1;
    dpci.pPoolSizes = &dps;
    VKCHECK(vk.CreateDescriptorPool(g_device, &dpci, nullptr, &g_descPool), "CreateDescriptorPool");

    VkDescriptorSetAllocateInfo dsai{VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO};
    dsai.descriptorPool = g_descPool;
    dsai.descriptorSetCount = 1;
    dsai.pSetLayouts = &g_descLayout;
    VKCHECK(vk.AllocateDescriptorSets(g_device, &dsai, &g_descSet), "AllocateDescriptorSets");

    VkDescriptorImageInfo dii{g_sampler, g_sceneView, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL};
    VkWriteDescriptorSet wds{VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET};
    wds.dstSet = g_descSet;
    wds.dstBinding = 0;
    wds.descriptorCount = 1;
    wds.descriptorType = VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
    wds.pImageInfo = &dii;
    vk.UpdateDescriptorSets(g_device, 1, &wds, 0, nullptr);

    VkAttachmentDescription att{};
    att.format = g_sc.format;
    att.samples = VK_SAMPLE_COUNT_1_BIT;
    att.loadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;    // vamos sobrescrever o quadro inteiro
    att.storeOp = VK_ATTACHMENT_STORE_OP_STORE;
    att.stencilLoadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
    att.stencilStoreOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
    att.initialLayout = VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;   // já transicionamos antes de começar o passe
    att.finalLayout = VK_IMAGE_LAYOUT_PRESENT_SRC_KHR;
    VkAttachmentReference attRef{0, VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL};
    VkSubpassDescription sub{};
    sub.pipelineBindPoint = VK_PIPELINE_BIND_POINT_GRAPHICS;
    sub.colorAttachmentCount = 1;
    sub.pColorAttachments = &attRef;
    VkRenderPassCreateInfo rpci{VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO};
    rpci.attachmentCount = 1;
    rpci.pAttachments = &att;
    rpci.subpassCount = 1;
    rpci.pSubpasses = &sub;
    VKCHECK(vk.CreateRenderPass(g_device, &rpci, nullptr, &g_renderPass), "CreateRenderPass");

    for (uint32_t i = 0; i < g_sc.imageCount; i++) {
        VkImageViewCreateInfo ivci{VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO};
        ivci.image = g_sc.images[i];
        ivci.viewType = VK_IMAGE_VIEW_TYPE_2D;
        ivci.format = g_sc.format;
        ivci.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};
        VKCHECK(vk.CreateImageView(g_device, &ivci, nullptr, &g_sc.imageViews[i]), "CreateImageView(swapchain)");
        VkFramebufferCreateInfo fbci{VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO};
        fbci.renderPass = g_renderPass;
        fbci.attachmentCount = 1;
        fbci.pAttachments = &g_sc.imageViews[i];
        fbci.width = g_sc.extent.width;
        fbci.height = g_sc.extent.height;
        fbci.layers = 1;
        VKCHECK(vk.CreateFramebuffer(g_device, &fbci, nullptr, &g_sc.framebuffers[i]), "CreateFramebuffer");
    }

    VkPushConstantRange pcr{VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(Params)};
    VkPipelineLayoutCreateInfo plci{VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO};
    plci.setLayoutCount = 1;
    plci.pSetLayouts = &g_descLayout;
    plci.pushConstantRangeCount = 1;
    plci.pPushConstantRanges = &pcr;
    VKCHECK(vk.CreatePipelineLayout(g_device, &plci, nullptr, &g_pipelineLayout), "CreatePipelineLayout");

    VkPipelineShaderStageCreateInfo stages[2] = {
        {VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO, nullptr, 0, VK_SHADER_STAGE_VERTEX_BIT, g_vsModule, "main", nullptr},
        {VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO, nullptr, 0, VK_SHADER_STAGE_FRAGMENT_BIT, g_fsModule, "main", nullptr},
    };
    VkPipelineVertexInputStateCreateInfo visci{VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO};
    VkPipelineInputAssemblyStateCreateInfo iasci{VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO};
    iasci.topology = VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
    VkViewport viewport{0, 0, (float)g_sc.extent.width, (float)g_sc.extent.height, 0.0f, 1.0f};
    VkRect2D scissor{{0, 0}, g_sc.extent};
    VkPipelineViewportStateCreateInfo vpsci{VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO};
    vpsci.viewportCount = 1;
    vpsci.pViewports = &viewport;
    vpsci.scissorCount = 1;
    vpsci.pScissors = &scissor;
    VkPipelineRasterizationStateCreateInfo rsci{VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO};
    rsci.polygonMode = VK_POLYGON_MODE_FILL;
    rsci.cullMode = VK_CULL_MODE_NONE;
    rsci.lineWidth = 1.0f;
    VkPipelineMultisampleStateCreateInfo msci{VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO};
    msci.rasterizationSamples = VK_SAMPLE_COUNT_1_BIT;
    VkPipelineColorBlendAttachmentState cbas{};
    cbas.colorWriteMask = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT | VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;
    VkPipelineColorBlendStateCreateInfo cbsci{VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO};
    cbsci.attachmentCount = 1;
    cbsci.pAttachments = &cbas;
    VkGraphicsPipelineCreateInfo gpci{VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO};
    gpci.stageCount = 2;
    gpci.pStages = stages;
    gpci.pVertexInputState = &visci;
    gpci.pInputAssemblyState = &iasci;
    gpci.pViewportState = &vpsci;
    gpci.pRasterizationState = &rsci;
    gpci.pMultisampleState = &msci;
    gpci.pColorBlendState = &cbsci;
    gpci.layout = g_pipelineLayout;
    gpci.renderPass = g_renderPass;
    gpci.subpass = 0;
    VKCHECK(vk.CreateGraphicsPipelines(g_device, VK_NULL_HANDLE, 1, &gpci, nullptr, &g_pipeline), "CreateGraphicsPipelines");

    // comando e sincronização: 1 fila (a mesma usada no present), 1 command buffer reaproveitado todo quadro
    VkCommandPoolCreateInfo cpci{VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO};
    cpci.flags = VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT;
    cpci.queueFamilyIndex = family_for_queue(presentQueue);   // família de verdade da fila de present, capturada via vkGetDeviceQueue
    VKCHECK(vk.CreateCommandPool(g_device, &cpci, nullptr, &g_cmdPool), "CreateCommandPool");
    VkCommandBufferAllocateInfo cbai{VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO};
    cbai.commandPool = g_cmdPool;
    cbai.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
    cbai.commandBufferCount = 1;
    VKCHECK(vk.AllocateCommandBuffers(g_device, &cbai, &g_cmdBuf), "AllocateCommandBuffers");
    VkSemaphoreCreateInfo semci{VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO};
    VKCHECK(vk.CreateSemaphore(g_device, &semci, nullptr, &g_renderDoneSem), "CreateSemaphore");

    g_params.uResolution[0] = (float)g_sc.extent.width;
    g_params.uResolution[1] = (float)g_sc.extent.height;
    g_draw_ready = true;
    LOG("etapa 4: TUDO pronto - a partir de agora o qUINT_ssr deve aparecer desenhado em cima do jogo");
#endif
}

/** Grava o quadro atual (imageIndex do swapchain) por cima com o shader, e devolve o semáforo que o
 *  present de verdade deve esperar. Se algo der errado aqui dentro, devolve VK_NULL_HANDLE (o chamador
 *  então usa os semáforos originais do jogo, sem desenhar nada neste quadro). */
static VkSemaphore draw_frame(VkQueue queue, uint32_t imageIndex, uint32_t waitCount, const VkSemaphore* waits) {
    if (!g_draw_ready || imageIndex >= g_sc.imageCount) return VK_NULL_HANDLE;
    VkImage img = g_sc.images[imageIndex];

    vk.ResetCommandBuffer(g_cmdBuf, 0);
    VkCommandBufferBeginInfo cbbi{VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO};
    cbbi.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
    if (vk.BeginCommandBuffer(g_cmdBuf, &cbbi) != VK_SUCCESS) return VK_NULL_HANDLE;

    auto barrier = [&](VkImage image, VkImageLayout oldL, VkImageLayout newL, VkAccessFlags srcA, VkAccessFlags dstA,
                       VkPipelineStageFlags srcS, VkPipelineStageFlags dstS) {
        VkImageMemoryBarrier b{VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER};
        b.srcAccessMask = srcA; b.dstAccessMask = dstA;
        b.oldLayout = oldL; b.newLayout = newL;
        b.srcQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        b.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        b.image = image;
        b.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};
        vk.CmdPipelineBarrier(g_cmdBuf, srcS, dstS, 0, 0, nullptr, 0, nullptr, 1, &b);
    };

    // o jogo entrega a imagem já em PRESENT_SRC_KHR (é exigência do próprio present) - copiamos pra nossa
    // imagem de cena, desenhamos por cima do original, e deixamos tudo de volta em PRESENT_SRC_KHR.
    barrier(img, VK_IMAGE_LAYOUT_PRESENT_SRC_KHR, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
            VK_ACCESS_MEMORY_READ_BIT, VK_ACCESS_TRANSFER_READ_BIT,
            VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT);
    barrier(g_sceneImage, VK_IMAGE_LAYOUT_UNDEFINED, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
            0, VK_ACCESS_TRANSFER_WRITE_BIT,
            VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT);

    VkImageCopy copy{};
    copy.srcSubresource = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1};
    copy.dstSubresource = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1};
    copy.extent = {g_sc.extent.width, g_sc.extent.height, 1};
    vk.CmdCopyImage(g_cmdBuf, img, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                     g_sceneImage, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, 1, &copy);

    barrier(g_sceneImage, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
            VK_ACCESS_TRANSFER_WRITE_BIT, VK_ACCESS_SHADER_READ_BIT,
            VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
    barrier(img, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL,
            VK_ACCESS_TRANSFER_READ_BIT, VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,
            VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT);

    VkRenderPassBeginInfo rpbi{VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO};
    rpbi.renderPass = g_renderPass;
    rpbi.framebuffer = g_sc.framebuffers[imageIndex];
    rpbi.renderArea = {{0, 0}, g_sc.extent};
    vk.CmdBeginRenderPass(g_cmdBuf, &rpbi, VK_SUBPASS_CONTENTS_INLINE);
    vk.CmdBindPipeline(g_cmdBuf, VK_PIPELINE_BIND_POINT_GRAPHICS, g_pipeline);
    vk.CmdBindDescriptorSets(g_cmdBuf, VK_PIPELINE_BIND_POINT_GRAPHICS, g_pipelineLayout, 0, 1, &g_descSet, 0, nullptr);
    vk.CmdPushConstants(g_cmdBuf, g_pipelineLayout, VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(Params), &g_params);
    vk.CmdDraw(g_cmdBuf, 3, 1, 0, 0);   // triângulo cheio de tela (gera o UV no vertex shader)
    vk.CmdEndRenderPass(g_cmdBuf);      // finalLayout da render pass já devolve pra PRESENT_SRC_KHR

    if (vk.EndCommandBuffer(g_cmdBuf) != VK_SUCCESS) return VK_NULL_HANDLE;

    VkPipelineStageFlags waitStage = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
    VkSubmitInfo si{VK_STRUCTURE_TYPE_SUBMIT_INFO};
    si.waitSemaphoreCount = waitCount;
    si.pWaitSemaphores = waits;
    si.pWaitDstStageMask = &waitStage;
    si.commandBufferCount = 1;
    si.pCommandBuffers = &g_cmdBuf;
    si.signalSemaphoreCount = 1;
    si.pSignalSemaphores = &g_renderDoneSem;
    if (vk.QueueSubmit(queue, 1, &si, VK_NULL_HANDLE) != VK_SUCCESS) return VK_NULL_HANDLE;
    return g_renderDoneSem;
}

// ============================================================================================
// A cadeia dlsym -> vkGet*ProcAddr -> vk* (intercepta de verdade, desde a etapa 3)
// ============================================================================================
static void try_hook_present(void* candidate) {
    if (!g_real_queuePresentKHR && candidate) {
        g_real_queuePresentKHR = candidate;
        LOG("etapa 3: vkQueuePresentKHR real capturado (%p)", candidate);
    }
}

static VkResult fake_vkQueuePresentKHR(VkQueue queue, const VkPresentInfoKHR* pPresentInfo) {
    long n = ++g_frame_count;
    if (n <= 5 || n % 300 == 0) LOG("etapa 3: quadro #%ld", n);

    if (!g_draw_ready && !g_draw_failed && !g_draw_building.exchange(true)) {
        build_draw_resources(queue);
        g_draw_building = false;
    }

    auto realPresent = reinterpret_cast<PFN_vkQueuePresentKHR>(g_real_queuePresentKHR);
    if (!realPresent) { LOG("etapa 3: ERRO - sem ponteiro real"); return VK_SUCCESS; }

    if (g_draw_ready && pPresentInfo && pPresentInfo->swapchainCount == 1) {
        uint32_t idx = pPresentInfo->pImageIndices[0];
        VkSemaphore done = draw_frame(queue, idx, pPresentInfo->waitSemaphoreCount, pPresentInfo->pWaitSemaphores);
        if (done != VK_NULL_HANDLE) {
            VkPresentInfoKHR patched = *pPresentInfo;
            patched.waitSemaphoreCount = 1;
            patched.pWaitSemaphores = &done;
            return realPresent(queue, &patched);
        }
    }
    return realPresent(queue, pPresentInfo);
}

static PFN_vkVoidFunction fake_vkGetDeviceProcAddr(VkDevice device, const char* name) {
    auto real = reinterpret_cast<PFN_vkGetDeviceProcAddr>(g_real_getDeviceProcAddr);
    PFN_vkVoidFunction realFn = real ? real(device, name) : nullptr;
    if (!name) return realFn;
    if (strcmp(name, "vkQueuePresentKHR") == 0) {
        try_hook_present(reinterpret_cast<void*>(realFn));
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkQueuePresentKHR);
    }
    if (strcmp(name, "vkCreateSwapchainKHR") == 0) {
        if (!g_real_createSwapchainKHR) g_real_createSwapchainKHR = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkCreateSwapchainKHR);
    }
    if (strcmp(name, "vkGetSwapchainImagesKHR") == 0) {
        if (!g_real_getSwapchainImagesKHR) g_real_getSwapchainImagesKHR = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkGetSwapchainImagesKHR);
    }
    if (strcmp(name, "vkGetDeviceQueue") == 0) {
        if (!g_real_getDeviceQueue) g_real_getDeviceQueue = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkGetDeviceQueue);
    }
    if (strcmp(name, "vkGetDeviceQueue2") == 0) {
        if (!g_real_getDeviceQueue2) g_real_getDeviceQueue2 = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkGetDeviceQueue2);
    }
    return realFn;
}

static PFN_vkVoidFunction fake_vkGetInstanceProcAddr(VkInstance instance, const char* name) {
    auto real = reinterpret_cast<PFN_vkGetInstanceProcAddr>(g_real_getInstanceProcAddr);
    PFN_vkVoidFunction realFn = real ? real(instance, name) : nullptr;
    if (!name) return realFn;
    if (strcmp(name, "vkCreateInstance") == 0) {
        if (!g_real_createInstance) g_real_createInstance = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkCreateInstance);
    }
    if (strcmp(name, "vkCreateDevice") == 0) {
        if (!g_real_createDevice) g_real_createDevice = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkCreateDevice);
    }
    if (strcmp(name, "vkQueuePresentKHR") == 0) {
        try_hook_present(reinterpret_cast<void*>(realFn));
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkQueuePresentKHR);
    }
    if (strcmp(name, "vkGetDeviceProcAddr") == 0) {
        if (!g_real_getDeviceProcAddr) g_real_getDeviceProcAddr = reinterpret_cast<void*>(realFn);
        return reinterpret_cast<PFN_vkVoidFunction>(&fake_vkGetDeviceProcAddr);
    }
    return realFn;
}

static void* fake_dlsym(void* handle, const char* name) {
    auto real = reinterpret_cast<PFN_dlsym_t>(g_real_dlsym);
    void* realAddr = real ? real(handle, name) : nullptr;
    if (!name) return realAddr;
    if (strcmp(name, "vkGetInstanceProcAddr") == 0) {
        if (!g_real_getInstanceProcAddr) g_real_getInstanceProcAddr = realAddr;
        return reinterpret_cast<void*>(&fake_vkGetInstanceProcAddr);
    }
    if (strcmp(name, "vkGetDeviceProcAddr") == 0) {
        if (!g_real_getDeviceProcAddr) g_real_getDeviceProcAddr = realAddr;
        return reinterpret_cast<void*>(&fake_vkGetDeviceProcAddr);
    }
    if (strcmp(name, "vkCreateInstance") == 0) {
        if (!g_real_createInstance) g_real_createInstance = realAddr;
        return reinterpret_cast<void*>(&fake_vkCreateInstance);
    }
    return realAddr;
}

static void do_hook_pass() {
    got::Target targets[] = { { "dlsym", reinterpret_cast<void*>(&fake_dlsym), &g_real_dlsym } };
    got::hook_all_modules(targets, 1);
}

static void* late_hook_thread(void*) {
    for (int i = 0; i < 20 && !g_real_queuePresentKHR; i++) {
        struct timespec ts{1, 0};
        nanosleep(&ts, nullptr);
        do_hook_pass();
    }
    LOG("etapa 3: %s", g_real_queuePresentKHR ? "interceptando vkQueuePresentKHR" :
        "depois de 20s ainda sem capturar vkQueuePresentKHR");
    return nullptr;
}

static void install_hooks() {
    g_real_dlsym = reinterpret_cast<void*>(&dlsym);
    do_hook_pass();
    pthread_t th;
    pthread_create(&th, nullptr, late_hook_thread, nullptr);
    pthread_detach(th);
}

// ============================================================================================
// JNI: assim que a biblioteca carrega, pede pro próprio Android abrir o serviço da janela flutuante do
// VMshader (outro app, outro processo) - pra não precisar abrir o VMshader manualmente antes do Roblox.
// Precisa que ShaderOverlayService esteja exported="true" no AndroidManifest do VMshader (ver v41).
// Usa API interna do Android (ActivityThread.currentApplication()) por reflexão: pode falhar dependendo
// da versão/ROM do aparelho (restrição de "hidden API") - se falhar, só loga, não derruba o Roblox.
// ============================================================================================
// ============================================================================================
// v42: SEM mais sobrepor outros apps. A "janela" vira um indicador desenhado dentro do próprio quadro do
// Roblox (ver o badge no fragment shader, mais abaixo) e os controles reais são os botões de VOLUME do
// aparelho - lidos aqui por JNI (API pública, android.media.AudioManager, sem API escondida), sem precisar
// de nenhuma tela/Service separado. Efeito colateral honesto: o volume de mídia do aparelho muda de
// verdade quando você usa os botões pra controlar o efeito (é assim que a gente lê o toque, não tem como
// evitar sem reescrever a tela inteira em cima do Vulkan).
// ============================================================================================
static JavaVM* g_jvm = nullptr;

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    g_jvm = vm;
    return JNI_VERSION_1_6;
}

/** android.app.ActivityThread.currentApplication() - API interna, por reflexão; pode falhar dependendo da
 *  versão/ROM do aparelho (restrição de "hidden API"). Se falhar, só loga - nunca derruba o Roblox. */
static jobject get_application_context(JNIEnv* env) {
    jclass activityThread = env->FindClass("android/app/ActivityThread");
    if (!activityThread || env->ExceptionCheck()) { env->ExceptionClear(); LOG("etapa 6: ActivityThread não encontrada"); return nullptr; }
    jmethodID currentApplication = env->GetStaticMethodID(activityThread, "currentApplication", "()Landroid/app/Application;");
    if (!currentApplication || env->ExceptionCheck()) { env->ExceptionClear(); LOG("etapa 6: currentApplication() não encontrado"); return nullptr; }
    jobject app = env->CallStaticObjectMethod(activityThread, currentApplication);
    if (!app || env->ExceptionCheck()) { env->ExceptionClear(); LOG("etapa 6: sem Application (ainda cedo demais?)"); return nullptr; }
    return app;
}

static void* volume_control_thread(void*) {
    struct timespec wait{2, 0};
    nanosleep(&wait, nullptr);   // dá tempo da Application do Roblox terminar de inicializar
    if (!g_jvm) { LOG("etapa 6: sem JavaVM (JNI_OnLoad não rodou?)"); return nullptr; }
    JNIEnv* env = nullptr;
    if (g_jvm->AttachCurrentThread(&env, nullptr) != JNI_OK || !env) { LOG("etapa 6: AttachCurrentThread falhou"); return nullptr; }

    jobject app = get_application_context(env);
    if (!app) { g_jvm->DetachCurrentThread(); return nullptr; }

    jclass contextCls = env->FindClass("android/content/Context");
    jmethodID getSystemService = env->GetMethodID(contextCls, "getSystemService", "(Ljava/lang/String;)Ljava/lang/Object;");
    jstring audioSvcName = env->NewStringUTF("audio");
    jobject audioManager = env->CallObjectMethod(app, getSystemService, audioSvcName);
    if (!audioManager || env->ExceptionCheck()) {
        env->ExceptionClear();
        LOG("etapa 6: não consegui pegar o AudioManager - controle por volume indisponível");
        g_jvm->DetachCurrentThread();
        return nullptr;
    }
    jclass amCls = env->FindClass("android/media/AudioManager");
    jmethodID getStreamVolume = env->GetMethodID(amCls, "getStreamVolume", "(I)I");
    const jint STREAM_MUSIC = 3;

    jint last = env->CallIntMethod(audioManager, getStreamVolume, STREAM_MUSIC);
    LOG("etapa 6: controle por volume pronto (nível atual %d) - cima aumenta/liga, baixo diminui/desliga o qUINT_ssr", (int)last);

    for (;;) {
        struct timespec poll{0, 150L * 1000000L};
        nanosleep(&poll, nullptr);
        jint cur = env->CallIntMethod(audioManager, getStreamVolume, STREAM_MUSIC);
        if (env->ExceptionCheck()) { env->ExceptionClear(); break; }
        if (cur != last) {
            if (cur > last) g_params.Forca = g_params.Forca + 0.15f > 1.0f ? 1.0f : g_params.Forca + 0.15f;
            else g_params.Forca = g_params.Forca - 0.15f < 0.0f ? 0.0f : g_params.Forca - 0.15f;
            LOG("etapa 6: volume %s -> Força do qUINT_ssr = %.2f", cur > last ? "+" : "-", g_params.Forca);
            last = cur;
        }
    }
    g_jvm->DetachCurrentThread();
    return nullptr;
}

__attribute__((constructor)) static void vmshader_entry() {
    LOG("== etapa 1: biblioteca carregada. processo=%s pid=%d ==", processName().c_str(), (int)getpid());

    void* vkLib = dlopen("libvulkan.so", RTLD_NOW | RTLD_NOLOAD);
    if (!vkLib) vkLib = dlopen("libvulkan.so", RTLD_NOW);
    if (!vkLib) LOG("etapa 2: libvulkan.so não encontrada (o jogo pode estar em OpenGL)");
    else {
        LOG("etapa 2: libvulkan.so ok");
        LOG("  vkGetInstanceProcAddr = %p", dlsym(vkLib, "vkGetInstanceProcAddr"));
        LOG("  vkQueuePresentKHR     = %p", dlsym(vkLib, "vkQueuePresentKHR"));
    }

    install_hooks();

    pthread_t th;
    pthread_create(&th, nullptr, volume_control_thread, nullptr);
    pthread_detach(th);
}
