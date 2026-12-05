#include "native/app/present_aspect.h"
#include "hle_test.h"

static void check_aspect(float actual, float expected)
{
    const float difference = actual - expected;
    HT_CHECK(difference > -0.001f && difference < 0.001f);
}

static void test_sd_ntsc_non_widescreen_uses_four_three(void)
{
    check_aspect(nc_present_auto_aspect(720, 480, false), 4.0f / 3.0f);
    check_aspect(nc_present_auto_aspect(1440, 960, false), 4.0f / 3.0f);
    check_aspect(nc_present_auto_aspect(360, 240, false), 4.0f / 3.0f);
}

static void test_sd_pal_non_widescreen_uses_four_three(void)
{
    check_aspect(nc_present_auto_aspect(720, 576, false), 4.0f / 3.0f);
    check_aspect(nc_present_auto_aspect(1440, 1152, false), 4.0f / 3.0f);
}

static void test_sd_widescreen_uses_sixteen_nine(void)
{
    check_aspect(nc_present_auto_aspect(720, 480, true), 16.0f / 9.0f);
    check_aspect(nc_present_auto_aspect(720, 576, true), 16.0f / 9.0f);
}

static void test_native_square_pixel_modes_keep_their_aspect(void)
{
    check_aspect(nc_present_auto_aspect(640, 480, false), 4.0f / 3.0f);
    check_aspect(nc_present_auto_aspect(1280, 720, false), 16.0f / 9.0f);
    check_aspect(nc_present_auto_aspect(1920, 1080, true), 16.0f / 9.0f);
}

int main(void)
{
    HT_RUN(test_sd_ntsc_non_widescreen_uses_four_three);
    HT_RUN(test_sd_pal_non_widescreen_uses_four_three);
    HT_RUN(test_sd_widescreen_uses_sixteen_nine);
    HT_RUN(test_native_square_pixel_modes_keep_their_aspect);
    HT_DONE();
}
