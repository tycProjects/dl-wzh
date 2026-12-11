cmake_minimum_required(VERSION 3.18)
project(vmshader_inject CXX)
set(CMAKE_CXX_STANDARD 17)

add_library(vmshader_inject SHARED inject.cpp)
find_library(log-lib log)
target_link_libraries(vmshader_inject ${log-lib} dl)

# Compilador de GLSL -> SPIR-V em tempo de execução, pra transformar o texto dos shaders de pasta em algo
# que a GPU entende. Vem pronto dentro do próprio NDK (todo NDK recente traz isso, é o mesmo "shaderc" que
# os exemplos oficiais de Vulkan da Google usam) - não precisa baixar nada à parte. Se por algum motivo
# esse NDK não tiver essa pasta, o app ainda compila, só pula a parte de compilar os shaders de verdade
# (ver inject.cpp, tudo dentro de #ifdef VMSHADER_HAS_SHADERC).
if(DEFINED ANDROID_NDK AND EXISTS "${ANDROID_NDK}/sources/third_party/shaderc/libshaderc/CMakeLists.txt")
    set(SHADERC_SKIP_TESTS ON CACHE BOOL "" FORCE)
    set(SHADERC_SKIP_EXAMPLES ON CACHE BOOL "" FORCE)
    set(SHADERC_SKIP_COPYRIGHT_CHECK ON CACHE BOOL "" FORCE)
    add_subdirectory("${ANDROID_NDK}/sources/third_party/shaderc/libshaderc" shaderc_build EXCLUDE_FROM_ALL)
    target_link_libraries(vmshader_inject shaderc)
    target_compile_definitions(vmshader_inject PRIVATE VMSHADER_HAS_SHADERC=1)
    message(STATUS "VMshader: shaderc encontrado e ligado (compilação de shader em tempo de execução ativa)")
else()
    message(WARNING "VMshader: shaderc não encontrado neste NDK - compilando SEM ele (ver inject.cpp)")
endif()
