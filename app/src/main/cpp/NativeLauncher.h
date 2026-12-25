#pragma once

#include <string>

namespace novahub {

// Inspects the PE/COFF headers of a Windows executable without launching it.
// Returns a compact JSON result for the Kotlin game-library layer.
std::string inspectPeFile(const std::string& path);

} // namespace novahub
