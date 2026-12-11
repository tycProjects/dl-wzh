// MyAutoDraw - loi C++ (Noel edition)
// Cung thuat toan 1-1 voi XmasCore.java (ban Java du phong). Sua 1 ben thi sua ca 2 ben.
#include <jni.h>
#include <vector>
#include <algorithm>
#include <cstdint>
#include <cstring>

namespace {

inline int dist2(uint32_t a, uint32_t b) {
    int dr = (int)((a >> 16) & 255) - (int)((b >> 16) & 255);
    int dg = (int)((a >> 8) & 255) - (int)((b >> 8) & 255);
    int db = (int)(a & 255) - (int)(b & 255);
    return dr * dr + dg * dg + db * db;
}

inline bool isBg(uint32_t c, uint32_t bg, int thr2) {
    return (c >> 24) < 128 || dist2(c, bg) <= thr2;
}

struct Tally {
    int cnt[4096];
    long long sr[4096], sg[4096], sb[4096];
    Tally() { std::memset(this, 0, sizeof(*this)); }
    int add(uint32_t c) {
        if ((c >> 24) < 128) return 0;
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
        cnt[bin]++;
        sr[bin] += r; sg[bin] += g; sb[bin] += b;
        return 1;
    }
};

int removeBg(uint32_t* px, int w, int h, int mode, int tol, int key, int shrink, int minIsland) {
    const int n = w * h;
    int t = tol * 441 / 100;
    const int thr2 = t * t;
    uint32_t bg;
    if (mode == 1) {
        Tally* tl = new Tally();
        int any = 0;
        for (int x = 0; x < w; x++) {
            any += tl->add(px[x]);
            if (h > 1) any += tl->add(px[(h - 1) * w + x]);
        }
        for (int y = 1; y < h - 1; y++) {
            any += tl->add(px[y * w]);
            if (w > 1) any += tl->add(px[y * w + w - 1]);
        }
        if (any == 0) { delete tl; return 0; }
        int best = 0;
        for (int i = 1; i < 4096; i++) if (tl->cnt[i] > tl->cnt[best]) best = i;
        long long cc = tl->cnt[best];
        bg = 0xFF000000u | ((uint32_t)((tl->sr[best] + cc / 2) / cc) << 16)
                         | ((uint32_t)((tl->sg[best] + cc / 2) / cc) << 8)
                         | (uint32_t)((tl->sb[best] + cc / 2) / cc);
        delete tl;
    } else {
        bg = (uint32_t)key | 0xFF000000u;
    }

    std::vector<uint8_t> mark(n, 0);
    if (mode == 1) {
        std::vector<int> q(n);
        int qh = 0, qt = 0;
        auto seed = [&](int i) {
            if (!mark[i] && isBg(px[i], bg, thr2)) { mark[i] = 1; q[qt++] = i; }
        };
        for (int x = 0; x < w; x++) { seed(x); seed((h - 1) * w + x); }
        for (int y = 0; y < h; y++) { seed(y * w); seed(y * w + w - 1); }
        while (qh < qt) {
            int i = q[qh++];
            int x = i % w, y = i / w;
            if (x > 0) seed(i - 1);
            if (x < w - 1) seed(i + 1);
            if (y > 0) seed(i - w);
            if (y < h - 1) seed(i + w);
        }
    } else {
        for (int i = 0; i < n; i++) if (isBg(px[i], bg, thr2)) mark[i] = 1;
    }

    for (int s = 0; s < shrink; s++) {
        std::vector<uint8_t> nm(mark);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (mark[i]) continue;
                if ((x > 0 && mark[i - 1]) || (x < w - 1 && mark[i + 1]) ||
                    (y > 0 && mark[i - w]) || (y < h - 1 && mark[i + w])) nm[i] = 1;
            }
        }
        mark.swap(nm);
    }

    if (minIsland > 1) {
        std::vector<int> q(n);
        std::vector<uint8_t> seen(n, 0);
        for (int s0 = 0; s0 < n; s0++) {
            if (mark[s0] || seen[s0]) continue;
            int qh = 0, qt = 0;
            q[qt++] = s0; seen[s0] = 1;
            while (qh < qt) {
                int i = q[qh++];
                int x = i % w, y = i / w;
                if (x > 0 && !mark[i - 1] && !seen[i - 1]) { seen[i - 1] = 1; q[qt++] = i - 1; }
                if (x < w - 1 && !mark[i + 1] && !seen[i + 1]) { seen[i + 1] = 1; q[qt++] = i + 1; }
                if (y > 0 && !mark[i - w] && !seen[i - w]) { seen[i - w] = 1; q[qt++] = i - w; }
                if (y < h - 1 && !mark[i + w] && !seen[i + w]) { seen[i + w] = 1; q[qt++] = i + w; }
            }
            if (qt < minIsland) for (int k = 0; k < qt; k++) mark[q[k]] = 1;
        }
    }

    int removed = 0;
    for (int i = 0; i < n; i++) if (mark[i]) { px[i] = 0; removed++; }
    return removed;
}

std::vector<int> buildLayers(const uint32_t* px, int w, int h, int maxColors, int alphaCut) {
    const int n = w * h;
    std::vector<int> cnt(4096, 0);
    std::vector<long long> sr(4096, 0), sg(4096, 0), sb(4096, 0);
    for (int i = 0; i < n; i++) {
        uint32_t c = px[i];
        if ((int)(c >> 24) < alphaCut) continue;
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
        cnt[bin]++; sr[bin] += r; sg[bin] += g; sb[bin] += b;
    }
    std::vector<int> bins;
    for (int i = 0; i < 4096; i++) if (cnt[i] > 0) bins.push_back(i);
    std::sort(bins.begin(), bins.end(), [&](int a, int b) {
        if (cnt[a] != cnt[b]) return cnt[a] > cnt[b];
        return a < b;
    });
    int k = (int)bins.size();
    if (maxColors > 0 && k > maxColors) k = maxColors;
    if (k == 0) return std::vector<int>(1, 0);
    std::vector<uint32_t> pal(k);
    std::vector<int> binToPal(4096, -1);
    for (int i = 0; i < k; i++) {
        int b = bins[i];
        long long c = cnt[b];
        pal[i] = ((uint32_t)((sr[b] + c / 2) / c) << 16) | ((uint32_t)((sg[b] + c / 2) / c) << 8) |
                 (uint32_t)((sb[b] + c / 2) / c);
        binToPal[b] = i;
    }
    std::vector<int16_t> asg(n);
    std::vector<int> pc(k, 0);
    for (int i = 0; i < n; i++) {
        uint32_t c = px[i];
        if ((int)(c >> 24) < alphaCut) { asg[i] = -1; continue; }
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
        int p = binToPal[bin];
        if (p < 0) {
            int best = 0, bd = 0x7fffffff;
            for (int j = 0; j < k; j++) {
                int d = dist2(c, pal[j]);
                if (d < bd) { bd = d; best = j; }
            }
            p = best;
        }
        asg[i] = (int16_t)p;
        pc[p]++;
    }
    std::vector<int> order(k);
    for (int i = 0; i < k; i++) order[i] = i;
    std::sort(order.begin(), order.end(), [&](int a, int b) {
        if (pc[a] != pc[b]) return pc[a] > pc[b];
        return a < b;
    });
    int used = 0, total = 0;
    for (int i = 0; i < k; i++) { if (pc[i] > 0) used++; total += pc[i]; }
    int head = 1 + used * 2;
    std::vector<int> out(head + total);
    out[0] = used;
    std::vector<int> off(k, 0);
    int pos = head, hi = 1;
    for (int oi = 0; oi < k; oi++) {
        int p = order[oi];
        if (pc[p] == 0) continue;
        out[hi++] = (int)(0xFF000000u | pal[p]);
        out[hi++] = pc[p];
        off[p] = pos;
        pos += pc[p];
    }
    for (int y = 0, i = 0; y < h; y++)
        for (int x = 0; x < w; x++, i++) {
            int p = asg[i];
            if (p >= 0) out[off[p]++] = (y << 16) | x;
        }
    return out;
}

struct Chain {
    int ex, ey, cells;
    std::vector<int> pts;
};

std::vector<int> buildStrokes(const int* pts, int count, int gapLink, int maxPts) {
    if (count <= 0) return std::vector<int>(1, 0);
    struct Run { int y, x0, x1; };
    std::vector<Run> runs;
    runs.reserve(count / 2 + 1);
    for (int i = 0; i < count;) {
        int y = pts[i] >> 16, x0 = pts[i] & 0xFFFF, x1 = x0;
        int j = i + 1;
        while (j < count && (pts[j] >> 16) == y && (pts[j] & 0xFFFF) == x1 + 1) { x1++; j++; }
        runs.push_back({y, x0, x1});
        i = j;
    }
    std::vector<Chain> chains;
    chains.reserve(runs.size());
    std::vector<int> active;
    active.reserve(256);
    for (size_t r = 0; r < runs.size(); r++) {
        int y = runs[r].y, x0 = runs[r].x0, x1 = runs[r].x1;
        size_t w2 = 0;
        for (size_t a = 0; a < active.size(); a++)
            if (chains[active[a]].ey >= y - gapLink) active[w2++] = active[a];
        active.resize(w2);
        int best = -1, bestD = 0x7fffffff;
        bool fromStart = true;
        for (size_t a = 0; a < active.size(); a++) {
            int c = active[a];
            if ((int)chains[c].pts.size() + 2 > maxPts) continue;
            int dy = std::abs(chains[c].ey - y);
            int dx0 = std::abs(chains[c].ex - x0), dx1 = std::abs(chains[c].ex - x1);
            int dxm = std::min(dx0, dx1);
            if (std::max(dxm, dy) > gapLink) continue;
            int d = dxm + dy;
            if (d < bestD) { bestD = d; best = c; fromStart = dx0 <= dx1; }
        }
        int c;
        if (best < 0) {
            chains.push_back(Chain{0, 0, 0, {}});
            c = (int)chains.size() - 1;
            active.push_back(c);
        } else {
            c = best;
        }
        int len = x1 - x0 + 1;
        int a0 = fromStart ? x0 : x1, a1 = fromStart ? x1 : x0;
        chains[c].pts.push_back((y << 16) | a0);
        if (len > 1) chains[c].pts.push_back((y << 16) | a1);
        chains[c].cells += len;
        chains[c].ex = len > 1 ? a1 : a0;
        chains[c].ey = y;
    }
    size_t total = 1;
    for (auto& ch : chains) total += 2 + ch.pts.size();
    std::vector<int> out;
    out.reserve(total);
    out.push_back((int)chains.size());
    for (auto& ch : chains) {
        out.push_back((int)ch.pts.size());
        out.push_back(ch.cells);
        out.insert(out.end(), ch.pts.begin(), ch.pts.end());
    }
    return out;
}

} // namespace

extern "C" {

JNIEXPORT jint JNICALL Java_com_myautodraw_XmasCore_nRemoveBg(JNIEnv* env, jclass, jintArray arr, jint w, jint h,
                                                              jint mode, jint tol, jint key, jint shrink,
                                                              jint minIsland) {
    if (!arr || w <= 0 || h <= 0) return 0;
    if (env->GetArrayLength(arr) < w * h) return 0;
    jint* p = env->GetIntArrayElements(arr, nullptr);
    if (!p) return 0;
    int r = removeBg((uint32_t*)p, w, h, mode, tol, key, shrink, minIsland);
    env->ReleaseIntArrayElements(arr, p, 0);
    return r;
}

JNIEXPORT jintArray JNICALL Java_com_myautodraw_XmasCore_nBuildLayers(JNIEnv* env, jclass, jintArray arr, jint w,
                                                                      jint h, jint maxColors, jint alphaCut) {
    if (!arr || w <= 0 || h <= 0) return nullptr;
    if (env->GetArrayLength(arr) < w * h) return nullptr;
    jint* p = env->GetIntArrayElements(arr, nullptr);
    if (!p) return nullptr;
    std::vector<int> r = buildLayers((const uint32_t*)p, w, h, maxColors, alphaCut);
    env->ReleaseIntArrayElements(arr, p, JNI_ABORT);
    jintArray out = env->NewIntArray((jsize)r.size());
    if (!out) return nullptr;
    env->SetIntArrayRegion(out, 0, (jsize)r.size(), (const jint*)r.data());
    return out;
}

JNIEXPORT jintArray JNICALL Java_com_myautodraw_XmasCore_nBuildStrokes(JNIEnv* env, jclass, jintArray arr, jint count,
                                                                       jint gapLink, jint maxPts) {
    if (!arr || count < 0) return nullptr;
    if (env->GetArrayLength(arr) < count) return nullptr;
    jint* p = env->GetIntArrayElements(arr, nullptr);
    if (!p) return nullptr;
    std::vector<int> r = buildStrokes((const int*)p, count, gapLink, maxPts);
    env->ReleaseIntArrayElements(arr, p, JNI_ABORT);
    jintArray out = env->NewIntArray((jsize)r.size());
    if (!out) return nullptr;
    env->SetIntArrayRegion(out, 0, (jsize)r.size(), (const jint*)r.data());
    return out;
}

} // extern "C"
