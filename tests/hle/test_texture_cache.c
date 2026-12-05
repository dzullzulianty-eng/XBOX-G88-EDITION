#include "native/hle/texture_cache.h"
#include "hle_test.h"

static void test_same_payload_has_same_hash(void)
{
    static const uint8_t a[] = { 0x10, 0x20, 0x30, 0x40, 0x00 };
    static const uint8_t b[] = { 0x10, 0x20, 0x30, 0x40, 0x00 };
    HT_CHECK(nc_texture_content_hash(a, sizeof(a)) ==
             nc_texture_content_hash(b, sizeof(b)));
}

static void test_different_payload_does_not_hit(void)
{
    static const uint8_t a[] = { 1, 2, 3, 4 };
    static const uint8_t b[] = { 1, 2, 3, 5 };
    const uint64_t ah = nc_texture_content_hash(a, sizeof(a));
    const uint64_t bh = nc_texture_content_hash(b, sizeof(b));
    HT_CHECK(ah != bh);
    HT_CHECK(!nc_texture_cache_hit(true, true, sizeof(a), ah, sizeof(b), bh));
}

static void test_cache_requires_enabled_valid_and_matching_length(void)
{
    static const uint8_t data[] = { 7, 8, 9 };
    const uint64_t hash = nc_texture_content_hash(data, sizeof(data));
    HT_CHECK(nc_texture_cache_hit(true, true, sizeof(data), hash, sizeof(data), hash));
    HT_CHECK(!nc_texture_cache_hit(false, true, sizeof(data), hash, sizeof(data), hash));
    HT_CHECK(!nc_texture_cache_hit(true, false, sizeof(data), hash, sizeof(data), hash));
    HT_CHECK(!nc_texture_cache_hit(true, true, sizeof(data) - 1, hash, sizeof(data), hash));
}

static void test_upload_size_linear_and_mips(void)
{
    uint64_t bytes = 0;
    HT_CHECK(nc_texture_upload_size(4, 4, 1, 1, 1, 1, 1, 4, &bytes));
    HT_CHECK(bytes == 64);
    HT_CHECK(nc_texture_upload_size(4, 4, 1, 3, 1, 1, 1, 4, &bytes));
    HT_CHECK(bytes == 84); /* 4x4 + 2x2 + 1x1 */
}

static void test_upload_size_dxt_cube_and_volume(void)
{
    uint64_t bytes = 0;
    HT_CHECK(nc_texture_upload_size(8, 8, 1, 2, 1, 4, 4, 8, &bytes));
    HT_CHECK(bytes == 40); /* BC1: 8x8 plus 4x4 */
    HT_CHECK(nc_texture_upload_size(4, 4, 1, 1, 6, 1, 1, 4, &bytes));
    HT_CHECK(bytes == 384); /* six RGBA cube faces */
    HT_CHECK(nc_texture_upload_size(4, 4, 4, 3, 1, 1, 1, 4, &bytes));
    HT_CHECK(bytes == 292); /* 4^3 + 2^3 + 1^3 RGBA volume */
}

static void test_upload_size_rejects_invalid_and_overflowing_layouts(void)
{
    uint64_t bytes = 0;
    HT_CHECK(!nc_texture_upload_size(0, 4, 1, 1, 1, 1, 1, 4, &bytes));
    HT_CHECK(!nc_texture_upload_size(4, 4, 1, 0, 1, 1, 1, 4, &bytes));
    HT_CHECK(!nc_texture_upload_size(4, 4, 1, 1, 2, 1, 1, 4, &bytes));
    HT_CHECK(!nc_texture_upload_size(4, 8, 1, 1, 6, 1, 1, 4, &bytes));
    HT_CHECK(!nc_texture_upload_size(4, 4, 1, 4, 1, 1, 1, 4, &bytes));
    HT_CHECK(!nc_texture_upload_size(65536, 65536, 1, 1, 1, 1, 1, 4, &bytes));
    HT_CHECK(!nc_texture_cache_hit(true, true, 0, 0, 0, 0));
}

int main(void)
{
    HT_RUN(test_same_payload_has_same_hash);
    HT_RUN(test_different_payload_does_not_hit);
    HT_RUN(test_cache_requires_enabled_valid_and_matching_length);
    HT_RUN(test_upload_size_linear_and_mips);
    HT_RUN(test_upload_size_dxt_cube_and_volume);
    HT_RUN(test_upload_size_rejects_invalid_and_overflowing_layouts);
    HT_DONE();
}
