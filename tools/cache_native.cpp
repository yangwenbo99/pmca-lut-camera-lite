// Desktop adapter around the production LUT compiler, evaluator and matrix fitter.
#include "../native/core.hpp"
#include "../native/preview_fit.hpp"
#include <iostream>
#include <stdexcept>
#include <string>

int main(int argc,char** argv){
    try{
        if(argc<2)throw std::runtime_error("expected prepare, matrix or apply");
        std::string mode=argv[1];sl::Lut lut;
        if(mode=="prepare"&&argc==5){
            try{lut.loadCompiled(argv[3],argv[4]);std::cout<<"binary reused\n";}
            catch(const std::exception&){lut.load(argv[2]);lut.saveCompiled(argv[3],argv[4]);std::cout<<"binary generated\n";}
        }else if((mode=="matrix"||mode=="apply")&&argc==4){
            lut.loadCompiled(argv[2],argv[3]);
            if(mode=="matrix")std::cout<<sl::fit_preview(lut).profile(argv[3]);
            else{
                uint8_t rgb[72];std::cin.read(reinterpret_cast<char*>(rgb),sizeof(rgb));
                if(std::cin.gcount()!=sizeof(rgb)||std::cin.peek()!=std::char_traits<char>::eof())throw std::runtime_error("expected 24 RGB8 chart colours");
                lut.apply(rgb,24);std::cout.write(reinterpret_cast<const char*>(rgb),sizeof(rgb));
            }
        }else throw std::runtime_error("invalid cache helper arguments");
        if(!std::cout)throw std::runtime_error("cannot write cache helper output");
    }catch(const std::exception& e){std::cerr<<e.what()<<'\n';return 1;}
}
