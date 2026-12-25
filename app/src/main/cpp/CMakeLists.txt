cmake_minimum_required(VERSION 3.22.1)
project(novahub_native LANGUAGES CXX)

add_library(
    novahub_native
    SHARED
    NativeLauncher.cpp
    NativeBridge.cpp
)

find_library(log-lib log)
find_library(android-lib android)

target_compile_features(novahub_native PRIVATE cxx_std_17)
target_compile_options(novahub_native PRIVATE -Wall -Wextra -Werror=return-type)
target_link_libraries(novahub_native ${log-lib} ${android-lib})
