#include "../native/preview_fit.hpp"
#include <algorithm>
#include <cmath>
#include <fstream>
#include <iostream>
#include <stdexcept>
static void check(bool value){if(!value)throw std::runtime_error("preview fit regression");}
int main(int argc,char** argv){
    try{
        check(argc==4);
        sl::Lut identity,colour;identity.load(argv[1]);colour.load(argv[2]);
        sl::PreviewFit id=sl::fit_preview(identity);check(id.mae<.01&&id.p95<.01);
        sl::PreviewFit fit=sl::fit_preview(colour);check(fit.mae<fit.identityMae&&fit.mae<8);
        for(int v:fit.matrix)check(v>=-2048&&v<=2048);
        for(int i=0;i<1024;i++)check(fit.gamma[i]>=0&&fit.gamma[i]<=1023&&(i==0||fit.gamma[i]>=fit.gamma[i-1]));
        // Independently recompute reported held-out errors against production LUT output.
        std::vector<uint8_t> input(4096*3);uint32_t seed=330063;
        for(auto& v:input){seed=1664525u*seed+1013904223u;v=uint8_t(seed>>24);}
        auto output=input;colour.apply(output.data(),4096);std::vector<double> errors;double mae=0;
        for(int i=0;i<4096;i++)for(int c=0;c<3;c++){
            double v=0;for(int j=0;j<3;j++)v+=fit.matrix[c*3+j]*input[i*3+j]/(1024.*255);
            v=std::max(0.,std::min(1.,v))*1023;int k=std::min(1022,int(v));
            double y=(fit.gamma[k]+(fit.gamma[k+1]-fit.gamma[k])*(v-k))*255/1023.;
            double e=std::abs(y-output[i*3+c]);errors.push_back(e);mae+=e;
        }
        std::sort(errors.begin(),errors.end());check(std::abs(mae/errors.size()-fit.mae)<1e-8);
        check(std::abs(errors[size_t((errors.size()-1)*.95)]-fit.p95)<1e-8);
        std::ofstream profile(argv[3]);profile<<fit.profile(std::string(64,'a'));profile.close();
        std::cout<<"PASS matrix/gamma: identity, improvement, quantized bounds/monotonicity and independent held-out error parity\n";
    }catch(const std::exception& e){std::cerr<<e.what()<<'\n';return 1;}
}
