#include "NativeLauncher.h"

#include <cstdint>
#include <fstream>
#include <sstream>
#include <string>
#include <vector>

namespace novahub {
namespace {

uint16_t readU16(const std::vector<uint8_t>& b, size_t p) {
    return static_cast<uint16_t>(b[p] | (static_cast<uint16_t>(b[p + 1]) << 8));
}

uint32_t readU32(const std::vector<uint8_t>& b, size_t p) {
    return static_cast<uint32_t>(b[p]) |
           (static_cast<uint32_t>(b[p + 1]) << 8) |
           (static_cast<uint32_t>(b[p + 2]) << 16) |
           (static_cast<uint32_t>(b[p + 3]) << 24);
}

std::string machineName(uint16_t machine) {
    switch (machine) {
        case 0x014c: return "x86";
        case 0x8664: return "x86_64";
        case 0x01c0:
        case 0x01c4: return "ARM";
        case 0xAA64: return "ARM64";
        default: return "unknown";
    }
}

} // namespace

std::string inspectPeFile(const std::string& path) {
    std::ifstream input(path, std::ios::binary | std::ios::ate);
    if (!input) return R"({"valid":false,"error":"cannot_open_file"})";

    const auto end = input.tellg();
    if (end < 64) return R"({"valid":false,"error":"file_too_small"})";
    const uint64_t fileSize = static_cast<uint64_t>(end);
    if (fileSize > 64ULL * 1024ULL * 1024ULL) {
        // Only read the DOS header and PE header; large game files remain supported.
    }

    std::vector<uint8_t> header(4096);
    input.seekg(0, std::ios::beg);
    input.read(reinterpret_cast<char*>(header.data()),
               static_cast<std::streamsize>(header.size()));
    header.resize(static_cast<size_t>(input.gcount()));

    if (header.size() < 64 || header[0] != 'M' || header[1] != 'Z') {
        return R"({"valid":false,"error":"missing_mz_signature"})";
    }

    const uint32_t peOffset = readU32(header, 0x3c);
    if (peOffset > header.size() || peOffset + 6 > header.size()) {
        return R"({"valid":false,"error":"invalid_pe_offset"})";
    }
    if (header[peOffset] != 'P' || header[peOffset + 1] != 'E' ||
        header[peOffset + 2] != 0 || header[peOffset + 3] != 0) {
        return R"({"valid":false,"error":"missing_pe_signature"})";
    }

    const uint16_t machine = readU16(header, peOffset + 4);
    std::ostringstream out;
    out << "{\"valid\":true,\"machine\":" << machine
        << ",\"architecture\":\"" << machineName(machine)
        << "\",\"fileSizeBytes\":" << fileSize << "}";
    return out.str();
}

} // namespace novahub
