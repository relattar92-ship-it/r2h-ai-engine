cmake_minimum_required(VERSION 3.22.1)

project(r2h_native VERSION 0.1.0 LANGUAGES CXX C)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# ─── llama.cpp integration ────────────────────────────────────────────────────
#
# Strategy A (recommended for offline / CI builds):
#   Add llama.cpp as a git submodule:
#     git submodule add https://github.com/ggerganov/llama.cpp \
#         engine-native/src/main/cpp/llama.cpp
#   Then re-sync the project. CMake picks it up automatically (path check below).
#
# Strategy B (default — internet required at first build):
#   FetchContent downloads llama.cpp during CMake configure phase.
#   Subsequent builds use the CMake cache; no repeated download.
#
# ─────────────────────────────────────────────────────────────────────────────

# Suppress llama.cpp's own tests, examples, and server to minimise build time.
set(LLAMA_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER   OFF CACHE BOOL "" FORCE)
# Keep as static library — r2h_native.so is the only deliverable .so in the APK.
set(BUILD_SHARED_LIBS    OFF CACHE BOOL "" FORCE)
# LLAMA_NATIVE=OFF is critical for cross-compilation: do not use host CPU features.
set(LLAMA_NATIVE         OFF CACHE BOOL "" FORCE)

if(EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/CMakeLists.txt")
    message(STATUS "r2h_native: using llama.cpp git submodule")
    add_subdirectory(llama.cpp EXCLUDE_FROM_ALL)
else()
    message(STATUS "r2h_native: llama.cpp submodule not found — using FetchContent")
    include(FetchContent)

    FetchContent_Declare(
        llama
        GIT_REPOSITORY https://github.com/ggerganov/llama.cpp.git
        # Pin to a specific build for reproducibility.
        # Update this tag to the latest stable build when upgrading.
        GIT_TAG        b4945
        GIT_SHALLOW    TRUE
        GIT_PROGRESS   TRUE
    )

    FetchContent_MakeAvailable(llama)
endif()

# ─── r2h_native shared library ───────────────────────────────────────────────

add_library(r2h_native SHARED r2h_native.cpp)

target_compile_options(r2h_native PRIVATE
    -Wall
    -Wextra
    -Werror
    -Wno-unused-parameter
)

# Android log library for __android_log_print.
find_library(log-lib log)

# Linking against the 'llama' target automatically pulls in ggml and any
# other transitive dependencies declared in llama.cpp's CMakeLists.txt.
target_link_libraries(
    r2h_native
    llama
    ${log-lib}
)
