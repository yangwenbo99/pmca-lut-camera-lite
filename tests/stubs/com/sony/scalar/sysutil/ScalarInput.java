package com.sony.scalar.sysutil;
import java.util.concurrent.ConcurrentHashMap;
public final class ScalarInput {
    public static boolean available,logicUnavailable;
    public static final ConcurrentHashMap<Integer,Integer> logical=new ConcurrentHashMap<Integer,Integer>(),status=new ConcurrentHashMap<Integer,Integer>();
    public static int getKeyLogicCode(int key,int type,int mode){if(!available||logicUnavailable)throw new UnsupportedOperationException();Integer value=logical.get(key);return value==null?1025:value;}
    public static final class KeyStatus {public int valid,status;KeyStatus(Integer value){valid=value==null?0:1;status=value==null?0:value;}}
    public static KeyStatus getKeyStatus(int key){if(!available)throw new UnsupportedOperationException();return new KeyStatus(status.get(key));}
}
