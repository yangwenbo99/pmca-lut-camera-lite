#include "../native/core.hpp"
#include <iostream>
#include <stdexcept>

int main(int argc,char** argv){
    try{
        if(argc!=4)throw std::runtime_error("expected source, compiled cache and digest");
        sl::Lut source,cached;source.load(argv[1]);cached.loadCompiled(argv[2],argv[3]);
        if(source.size()!=cached.size()||source.valuesQ12()!=cached.valuesQ12())throw std::runtime_error("compiled values differ");
        for(int c=0;c<3;c++)for(int i=0;i<256;i++){
            const sl::Axis &a=source.axis(c,i),&b=cached.axis(c,i);
            if(a.base!=b.base||a.delta!=b.delta||a.fraction!=b.fraction)throw std::runtime_error("compiled axes differ");
        }
        std::vector<uint8_t> a(65536*3);uint32_t seed=42;
        for(auto& v:a){seed=1664525u*seed+1013904223u;v=seed>>24;}auto b=a;
        source.apply(a.data(),65536);cached.apply(b.data(),65536);
        if(a!=b)throw std::runtime_error("compiled evaluation differs");
        std::cout<<"PASS PC binary: production parser/loader values, domain axes and 65536 RGB samples match\n";
    }catch(const std::exception& e){std::cerr<<e.what()<<'\n';return 1;}
}
