// Vita3K emulator project
// Copyright (C) 2026 Vita3K team
//
// This program is free software; you can redistribute it and/or modify
// it under the terms of the GNU General Public License as published by
// the Free Software Foundation; either version 2 of the License, or
// (at your option) any later version.
//
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
// GNU General Public License for more details.
//
// You should have received a copy of the GNU General Public License along
// with this program; if not, write to the Free Software Foundation, Inc.,
// 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA.

#pragma once

#include <cstddef>
#include <cstdint>
#include <limits>
#include <vector>

namespace renderer {

// Runtime cache for guest texture-content hashes. It is deliberately kept
// separate from shader/pipeline caches and is not persisted: guest memory is
// mutable and guest addresses may be reused between sessions.
class TextureHashCache {
public:
    void init(const size_t capacity) {
        entries.assign(capacity, Entry{});
        generation = 1;
    }

    // Invalidate the cached generation without discarding old values. Keeping
    // the previous value lets the caller avoid re-uploading an unchanged texture.
    void invalidate_all() {
        if (generation == std::numeric_limits<uint64_t>::max()) {
            for (auto &entry : entries)
                entry = {};
            generation = 1;
            return;
        }

        ++generation;
    }

    // A texture LRU slot can be reused for a different guest texture.
    void invalidate(const size_t index) {
        if (index < entries.size())
            entries[index] = {};
    }

    bool is_current(const size_t index) const {
        return index < entries.size()
            && entries[index].valid
            && entries[index].generation == generation;
    }

    bool has_value(const size_t index) const {
        return index < entries.size() && entries[index].valid;
    }

    uint64_t get(const size_t index) const {
        return has_value(index) ? entries[index].value : 0;
    }

    void store(const size_t index, const uint64_t value) {
        if (index >= entries.size())
            return;

        entries[index].value = value;
        entries[index].generation = generation;
        entries[index].valid = true;
    }

private:
    struct Entry {
        uint64_t value = 0;
        uint64_t generation = 0;
        bool valid = false;
    };

    std::vector<Entry> entries;
    uint64_t generation = 1;
};

} // namespace renderer
