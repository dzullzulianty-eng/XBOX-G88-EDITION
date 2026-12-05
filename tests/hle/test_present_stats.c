#include "native/app/present_stats.h"
#include "hle_test.h"

static void check_float(float actual, float expected)
{
    const float difference = actual - expected;
    HT_CHECK(difference > -0.02f && difference < 0.02f);
}

static void test_host_present_rate_uses_actual_present_count(void)
{
    NcPresentStatsState stats = {0};

    nc_present_stats_update(&stats, 1000000000ull, 100);
    nc_present_stats_update(&stats, 1500000000ull, 130);

    check_float(stats.fps, 60.0f);
    check_float(stats.avg_ms, 1000.0f / 60.0f);
    check_float(stats.last_ms, 500.0f / 30.0f);
}

static void test_no_new_present_reports_zero_window_rate(void)
{
    NcPresentStatsState stats = {0};

    nc_present_stats_update(&stats, 1000000000ull, 25);
    nc_present_stats_update(&stats, 1500000000ull, 25);

    check_float(stats.fps, 0.0f);
    check_float(stats.avg_ms, 0.0f);
}

static void test_guest_front_counter_is_not_a_host_present_counter(void)
{
    NcPresentStatsState stats = {0};

    nc_present_stats_update(&stats, 1000000000ull, 0);
    /* A single Android present after many guest front-buffer promotions. */
    nc_present_stats_update(&stats, 1500000000ull, 1);

    check_float(stats.fps, 2.0f);
    check_float(stats.avg_ms, 500.0f);
}

static void test_counter_reset_rebases_without_unsigned_underflow(void)
{
    NcPresentStatsState stats = {0};

    nc_present_stats_update(&stats, 1000000000ull, 40);
    nc_present_stats_update(&stats, 1500000000ull, 55);
    nc_present_stats_update(&stats, 1600000000ull, 2);

    check_float(stats.fps, 0.0f);
    check_float(stats.avg_ms, 0.0f);
    HT_CHECK(stats.seen_presented == 2);
}

int main(void)
{
    HT_RUN(test_host_present_rate_uses_actual_present_count);
    HT_RUN(test_no_new_present_reports_zero_window_rate);
    HT_RUN(test_guest_front_counter_is_not_a_host_present_counter);
    HT_RUN(test_counter_reset_rebases_without_unsigned_underflow);
    HT_DONE();
}
