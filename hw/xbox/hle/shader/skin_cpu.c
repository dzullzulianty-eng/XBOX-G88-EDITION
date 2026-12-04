#include "hw/xbox/hle/shader/skin_cpu.h"

#include <math.h>
#include <stddef.h>

static bool finite4(const float v[4])
{
    return isfinite(v[0]) && isfinite(v[1]) && isfinite(v[2]) && isfinite(v[3]);
}

static void transform_rows(const float m[16], const float v[4], float out[4])
{
    for (unsigned r = 0; r < 4; r++) {
        const float *row = m + 4 * r;
        out[r] = row[0] * v[0] + row[1] * v[1] + row[2] * v[2] + row[3] * v[3];
    }
}

bool hle_ffhw_cpu_skin_vertex(const float position[4], const float normal[3],
                              const float weights[4], uint8_t skin_mode,
                              const float model_view[4][16],
                              const float inverse_model_view[4][16],
                              float out_position[4], float out_normal[3])
{
    static const uint8_t k_bones[7] = { 0, 2, 2, 3, 3, 4, 4 };
    static const uint8_t k_mix[7] = { 0, 1, 0, 1, 0, 1, 0 };
    if (!position || !normal || !weights || !model_view || !inverse_model_view ||
        !out_position || !out_normal || skin_mode < 1 || skin_mode > 6 ||
        !finite4(position) || !finite4(weights) || !isfinite(normal[0]) ||
        !isfinite(normal[1]) || !isfinite(normal[2])) {
        return false;
    }

    const unsigned bones = k_bones[skin_mode];
    const bool mix = k_mix[skin_mode] != 0;
    float w[4] = { 0, 0, 0, 0 };
    float remaining = 1.0f;
    for (unsigned i = 0; i < bones; i++) {
        if (mix && i == bones - 1) {
            w[i] = remaining;
        } else {
            w[i] = weights[i];
            if (mix) {
                remaining -= w[i];
            }
        }
        if (!isfinite(w[i])) {
            return false;
        }
    }

    const float p[4] = { position[0], position[1], position[2], position[3] };
    const float n[4] = { normal[0], normal[1], normal[2], 0.0f };
    float skinned_p[4] = { 0, 0, 0, 0 };
    float skinned_n[4] = { 0, 0, 0, 0 };
    for (unsigned i = 0; i < bones; i++) {
        float tp[4], tn[4];
        transform_rows(model_view[i], p, tp);
        transform_rows(inverse_model_view[i], n, tn);
        for (unsigned c = 0; c < 4; c++) {
            skinned_p[c] += tp[c] * w[i];
            skinned_n[c] += tn[c] * w[i];
        }
    }
    if (!finite4(skinned_p) || !finite4(skinned_n)) {
        return false;
    }
    for (unsigned c = 0; c < 4; c++) {
        out_position[c] = skinned_p[c];
    }
    for (unsigned c = 0; c < 3; c++) {
        out_normal[c] = skinned_n[c];
    }
    return true;
}
