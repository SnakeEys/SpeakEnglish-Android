cmake_minimum_required(VERSION 3.22.1)
project(espeakg2p C)

# 预编译的 libespeak-ng.so 随仓库入库（app/src/main/jniLibs/arm64-v8a/），
# 这里只编译薄薄的 JNI 桥，不重新构建 eSpeak。
add_library(espeak-ng SHARED IMPORTED)
set_target_properties(espeak-ng PROPERTIES
    IMPORTED_LOCATION ${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libespeak-ng.so)

add_library(espeakg2p SHARED espeak_g2p_jni.c)
set_target_properties(espeakg2p PROPERTIES C_STANDARD 11)
target_include_directories(espeakg2p PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/include)

find_library(log-lib log)
find_library(android-lib android)
target_link_libraries(espeakg2p espeak-ng ${log-lib} ${android-lib})
