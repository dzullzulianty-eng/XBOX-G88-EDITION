#include "hw/xbox/hle/shader/skin_cpu.h"
#include "hle_test.h"
#include <math.h>
#include <string.h>

static void identity(float m[4][16])
{
    memset(m, 0, 4 * 16 * sizeof(float));
    for (unsigned b = 0; b < 4; b++) {
        for (unsigned i = 0; i < 4; i++) m[b][i * 4 + i] = 1.0f;
    }
}

static void test_two_bone_mix(void)
{
    float mv[4][16], inv[4][16], p[4] = { 1, 2, 3, 1 }, n[3] = { 0, 1, 0 };
    float w[4] = { 0.25f, 0, 0, 0 }, op[4], on[3];
    identity(mv); identity(inv);
    mv[0][3] = 2.0f;
    mv[1][3] = 4.0f;
    HT_CHECK(hle_ffhw_cpu_skin_vertex(p, n, w, 1, mv, inv, op, on));
    HT_CHECK(fabsf(op[0] - 4.5f) < 1e-6f);
    HT_CHECK(fabsf(op[1] - 2.0f) < 1e-6f);
    HT_CHECK(fabsf(on[1] - 1.0f) < 1e-6f);
}

static void test_explicit_weights(void)
{
    float mv[4][16], inv[4][16], p[4] = { 1, 0, 0, 1 }, n[3] = { 0, 0, 1 };
    float w[4] = { 0.25f, 0.50f, 0, 0 }, op[4], on[3];
    identity(mv); identity(inv);
    mv[0][3] = 2.0f; mv[1][3] = 4.0f;
    HT_CHECK(hle_ffhw_cpu_skin_vertex(p, n, w, 2, mv, inv, op, on));
    HT_CHECK(fabsf(op[0] - 3.25f) < 1e-6f);
    HT_CHECK(fabsf(op[3] - 0.75f) < 1e-6f);
}

static void test_four_bone_mix(void)
{
    float mv[4][16], inv[4][16], p[4] = { 0, 0, 0, 1 }, n[3] = { 1, 0, 0 };
    float w[4] = { 0.1f, 0.2f, 0.3f, 0 }, op[4], on[3];
    identity(mv); identity(inv);
    mv[0][3] = 1; mv[1][3] = 2; mv[2][3] = 3; mv[3][3] = 4;
    HT_CHECK(hle_ffhw_cpu_skin_vertex(p, n, w, 5, mv, inv, op, on));
    HT_CHECK(fabsf(op[0] - 3.0f) < 1e-6f);
}


static void test_all_skin_modes(void)
{
    float mv[4][16], inv[4][16], p[4] = { 0, 0, 0, 1 }, n[3] = { 0, 1, 0 };
    const float w[4] = { 0.1f, 0.2f, 0.3f, 0.4f };
    const float expected[7] = { 0, 1.9f, 0.5f, 2.6f, 1.4f, 3.0f, 3.0f };
    float op[4], on[3];
    identity(mv); identity(inv);
    for (unsigned i = 0; i < 4; i++) mv[i][3] = (float)(i + 1);
    for (uint8_t mode = 1; mode <= 6; mode++) {
        HT_CHECK(hle_ffhw_cpu_skin_vertex(p, n, w, mode, mv, inv, op, on));
        HT_CHECK(fabsf(op[0] - expected[mode]) < 1e-5f);
    }
}

static void test_invalid_input(void)
{
    float mv[4][16], inv[4][16], p[4] = { 0, 0, 0, 1 }, n[3] = { 0, 1, 0 };
    float w[4] = { 0, 0, 0, 0 }, op[4], on[3];
    identity(mv); identity(inv);
    HT_CHECK(!hle_ffhw_cpu_skin_vertex(p, n, w, 0, mv, inv, op, on));
    p[0] = NAN;
    HT_CHECK(!hle_ffhw_cpu_skin_vertex(p, n, w, 1, mv, inv, op, on));
}

int main(void)
{
    HT_RUN(test_two_bone_mix);
    HT_RUN(test_explicit_weights);
    HT_RUN(test_four_bone_mix);
    HT_RUN(test_all_skin_modes);
    HT_RUN(test_invalid_input);
    HT_DONE();
}
