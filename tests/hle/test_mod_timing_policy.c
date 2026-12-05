#include "native/core/mod_timing_policy.h"
#include "hle_test.h"

static void test_standard_refresh_never_multiplies(void)
{
    HT_CHECK(nc_mod_refresh_multiplier(60, 0, 0) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(60, 4, 4) == 1);
}

static void test_high_refresh_requires_every_enabled_patch(void)
{
    HT_CHECK(nc_mod_refresh_multiplier(120, 2, 2) == 2);
    HT_CHECK(nc_mod_refresh_multiplier(180, 3, 3) == 3);
    HT_CHECK(nc_mod_refresh_multiplier(240, 4, 4) == 4);
    HT_CHECK(nc_mod_refresh_multiplier(120, 2, 1) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(120, 2, 0) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(120, 0, 0) == 1);
}

static void test_unsupported_refresh_rates_fall_back_to_60hz(void)
{
    HT_CHECK(nc_mod_refresh_multiplier(0, 4, 4) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(50, 4, 4) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(90, 4, 4) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(144, 4, 4) == 1);
    HT_CHECK(nc_mod_refresh_multiplier(300, 4, 4) == 1);
}

int main(void)
{
    HT_RUN(test_standard_refresh_never_multiplies);
    HT_RUN(test_high_refresh_requires_every_enabled_patch);
    HT_RUN(test_unsupported_refresh_rates_fall_back_to_60hz);
    HT_DONE();
}
