#pragma once
#include <cstddef>
#include <cstdint>

namespace sl {
// The sampling buffer belongs to us, not Android. Convert its RGBA bytes into
// numeric Java Color values; JNI copies integers, independent of Bitmap layout.
inline void reviewArgb(int32_t* pixels,size_t count){
    for(size_t i=0;i<count;i++){
        const uint8_t* p=reinterpret_cast<const uint8_t*>(pixels+i);
        pixels[i]=static_cast<int32_t>((uint32_t(p[3])<<24)|(uint32_t(p[0])<<16)|(uint32_t(p[1])<<8)|p[2]);
    }
}
}
