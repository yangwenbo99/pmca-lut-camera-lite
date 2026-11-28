// Exercise the production prepareLut loader; device-only JNI sections are unlinked.
#include "../native/device_memory.cpp"
#include <fstream>
#include <iostream>

static void check(bool ok){if(!ok)throw std::runtime_error("cache lifecycle assertion failed");}
static void state(const CachedLut& lut,const char* value){
    check(lut.loadInfo.find(std::string("\"cache\":\"")+value+"\"")!=std::string::npos);
}
static void same(const CachedLut& a,const CachedLut& b){
    check(a.lut.valuesQ12()==b.lut.valuesQ12());
    for(int c=0;c<3;++c)for(int x=0;x<256;++x){
        const sl::Axis& u=a.lut.axis(c,x);const sl::Axis& v=b.lut.axis(c,x);
        check(u.base==v.base&&u.delta==v.delta&&u.fraction==v.fraction);
    }
}
int main(int argc,char** argv){try{
    check(argc>=3);std::string cube=argv[1],directory=argv[2],bin=directory+"/COLOR17.BIN",id(64,'a');
    std::remove(bin.c_str());
    std::unique_ptr<CachedLut> cold(prepareLut(cube,bin,id,1,8));state(*cold,"rebuilt");
    // A valid binary does not need to open/parse the text at all.
    std::unique_ptr<CachedLut> warm(prepareLut(directory+"/ABSENT.CUB",bin,id,1,8));
    state(*warm,"hit");same(*cold,*warm);check(warm->loadInfo.find("\"text_parse_ms\":0")!=std::string::npos);
    {std::ofstream broken(bin.c_str(),std::ios::binary|std::ios::trunc);broken<<"broken";}
    std::unique_ptr<CachedLut> rebuilt(prepareLut(cube,bin,id,1,8));state(*rebuilt,"rebuilt");same(*cold,*rebuilt);
    std::unique_ptr<CachedLut> stale(prepareLut(cube,bin,std::string(64,'b'),1,8));state(*stale,"rebuilt");same(*cold,*stale);
    std::unique_ptr<CachedLut> failedWrite(prepareLut(cube,directory+"/MISSING/TABLE.BIN",id,1,8));
    state(*failedWrite,"write_failed");same(*cold,*failedWrite);
    check(std::remove(bin.c_str())==0);
    // Deleting disk caches does not invalidate a previously loaded LUT.
    same(*cold,*warm);
    std::unique_ptr<CachedLut> cleared(prepareLut(cube,bin,id,1,8));state(*cleared,"rebuilt");same(*cold,*cleared);
    std::cout<<"PASS production LUT cache loader: cold build, warm hit without text, corrupt/stale rebuild, write-failure fallback, loaded LUT survives deletion\n";
    for(int file=3;file<argc;++file){
        sl::Lut look;look.load(argv[file]);check(look.size()==17||look.size()==33);
        std::vector<uint32_t> pixels(256);std::vector<uint8_t> rgb(256*3);
        for(int i=0;i<256;++i){rgb[i*3]=i;rgb[i*3+1]=255-i;rgb[i*3+2]=i/2;pixels[i]=(uint32_t(i)<<16)|(uint32_t(255-i)<<8)|(i/2);}
        look.applyArgb(pixels.data(),pixels.size());look.apply(rgb.data(),pixels.size());
        for(int i=0;i<256;++i)check(pixels[i]==(0xff000000u|(uint32_t(rgb[i*3])<<16)|(uint32_t(rgb[i*3+1])<<8)|rgb[i*3+2]));
        look.saveCompiled(bin,id);sl::Lut cached;cached.loadCompiled(bin,id);check(cached.valuesQ12()==look.valuesQ12());
    }
    std::cout<<"PASS curated LUT assets: parser, compiled round trip and numeric ARGB sample preview channels/alpha ("<<argc-3<<" files)\n";
    return 0;
}catch(const std::exception& e){std::cerr<<e.what()<<'\n';return 1;}}
