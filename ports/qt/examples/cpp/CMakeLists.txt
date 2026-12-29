# Apache-2.0. The LiquidGlass Qt Quick example in C++. It shows the same main.qml as the Python one.
#   cmake -S . -B build -DCMAKE_PREFIX_PATH=<Qt>/<version>/<kit> && cmake --build build
cmake_minimum_required(VERSION 3.22)
project(LiquidGlassExample LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
find_package(Qt6 6.8 REQUIRED COMPONENTS Quick ShaderTools)
qt_standard_project_setup()

set(PORT "${CMAKE_CURRENT_SOURCE_DIR}/../..")
qt_add_executable(liquidglass_example main.cpp)
target_link_libraries(liquidglass_example PRIVATE Qt6::Quick)

# The LiquidGlass module, inside the program.
qt_add_resources(liquidglass_example "liquidglass_qml" PREFIX "/liquidglass" BASE "${PORT}" FILES
    "${PORT}/LiquidGlass/qmldir"
    "${PORT}/LiquidGlass/GlassSurface.qml"
    "${PORT}/LiquidGlass/GlassEffect.qml"
    "${PORT}/LiquidGlass/material.js"
    "${PORT}/examples/pyside/main.qml")

# Its shaders, compiled by qsb as part of the build.
qt_add_shaders(liquidglass_example "liquidglass_shaders" PREFIX "/liquidglass" BASE "${PORT}"
    GLSL "300 es,330" HLSL 50 MSL 12 FILES
    "${PORT}/LiquidGlass/shaders/liquidglass.vert"
    "${PORT}/LiquidGlass/shaders/liquidglass.frag")
