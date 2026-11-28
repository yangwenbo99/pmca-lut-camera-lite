package io.github.englandlobster.lutcamera;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Focus area, flexible-spot AF point and the camera's own face-priority AF.
 * Pure: no Android types. Point preview follows native quantization/bounds and
 * cancel restores the entry setting. Face priority only toggles Sony's face-detection-mode; the app
 * never requests the vendor face-frame overlay (on the A7R II that overlay
 * cancelled the direct shutter) and never draws a face box. */
final class FocusControls {
    interface Driver extends ParameterDriver {
        /** Commit area and point; Sony quantizes to its AF grid. */
        void setFocusArea(String area,int x,int y) throws Exception;
        void activateFocusArea(String area) throws Exception;
        void setFaceDetection(String mode) throws Exception;
        List<String> spotSizes() throws Exception;
        String spotSize() throws Exception;
        void spotSize(String value) throws Exception;
    }
    interface Log { void log(String name,String detail); }
    static final String FLEX="flex-spot";
    static final int STEP=100,LIMIT=1000;

    private final Driver driver;
    private final Log log;
    private Map<String,String> original;
    private final List<String> areas=new ArrayList<String>();
    private final List<String> advertisedAreas=new ArrayList<String>();
    private String area,face;
    private boolean faceAvailable,pointAvailable,editing;
    private int x,y,editX,editY;
    private final List<String> sizes=new ArrayList<String>();
    private String originalSize,editSize,editArea;
    private Map<String,String> pointBefore;
    private String sizeBefore;

    FocusControls(Driver driver,Log log){this.driver=driver;this.log=log;}

    static final class Memory {
        String area,face;int x=Integer.MIN_VALUE,y=Integer.MIN_VALUE;
        String encode(){
            StringBuilder s=new StringBuilder();
            if(area!=null)s.append("area=").append(area).append(';');
            if(face!=null)s.append("face=").append(face).append(';');
            if(x!=Integer.MIN_VALUE&&y!=Integer.MIN_VALUE)s.append("point=").append(x).append(',').append(y).append(';');
            return s.toString();
        }
        static Memory decode(String text){
            Memory m=new Memory();if(text==null)return m;
            for(String item:text.split(";")){
                int at=item.indexOf('=');if(at<=0)continue;
                String key=item.substring(0,at),value=item.substring(at+1);
                try{
                    if(key.equals("area")&&value.matches("[a-z0-9-]{1,40}"))m.area=value;
                    else if(key.equals("face")&&(value.equals("auto")||value.equals("off")))m.face=value;
                    else if(key.equals("point")){
                        String[] xy=value.split(",");
                        if(xy.length==2){m.x=clamp(Integer.parseInt(xy[0]));m.y=clamp(Integer.parseInt(xy[1]));}
                    }
                }catch(RuntimeException ignored){}
            }
            return m;
        }
    }
    Memory memory(){
        Memory m=new Memory();m.area=area;m.face=faceAvailable?face:null;
        if(pointAvailable){m.x=x;m.y=y;}
        return m;
    }

    static int clamp(int v){return Math.max(-LIMIT,Math.min(LIMIT,v));}
    private static int number(String v){try{return Integer.parseInt(v);}catch(RuntimeException e){return 0;}}
    private static boolean userSelectable(String value){
        return value.equals("multi")||value.equals("wide")||value.equals("zone")||value.equals("local")||value.equals("center")
            ||value.equals(FLEX)||value.equals("flex-spot-s")||value.equals("flex-spot-m")||value.equals("flex-spot-l")
            ||value.equals("expand-flex-spot")||value.equals("expanded-flex-spot");
    }
    /** Retain raw advertised spellings even when the UI shows one family. */
    private static final String[][] ALIASES={{"multi","wide"},{"zone","local"}};
    static boolean sameArea(String a,String b){
        if(a==null||b==null)return false;
        if(a.equals(b))return true;
        for(String[] pair:ALIASES)if((a.equals(pair[0])&&b.equals(pair[1]))||(a.equals(pair[1])&&b.equals(pair[0])))return true;
        return false;
    }
    private static List<String> values(String csv){
        List<String> out=new ArrayList<String>();
        if(csv!=null)for(String v:csv.split(",")){v=v.trim();if(v.length()>0&&!out.contains(v))out.add(v);}
        return out;
    }
    private static List<String> areaValues(List<String> advertised,String current){
        List<String> out=new ArrayList<String>();
        for(String v:advertised)if(userSelectable(v))out.add(v);
        for(String[] alias:ALIASES)
            if(out.contains(alias[0])&&out.contains(alias[1]))
                out.remove(alias[1].equals(current)?alias[0]:alias[1]);
        return out;
    }
    private void log(String name,String detail){if(log!=null)log.log(name,detail);}

    void open(Memory remembered)throws Exception{open(remembered,null);}
    private static final String[] NATIVE_KEYS={"focus-area-type","focus-point-x+focus-point-y","face-detection-mode"};
    /** @param pending native settings an earlier session did not restore, or null */
    void open(Memory remembered,NativeSettings.Pending pending)throws Exception{
        if(original!=null)throw new IllegalStateException("focus session already entered");
        Map<String,String> p=driver.read();
        Map<String,String> saved=new LinkedHashMap<String,String>();
        for(String key:new String[]{"focus-area-type","focus-point-x","focus-point-y","face-detection-mode"})
            if(p.get(key)!=null)saved.put(key,p.get(key));
        List<String> adopted=NativeSettings.adopt(saved,pending,NATIVE_KEYS);
        if(!adopted.isEmpty())log("focus_native_recovered",adopted.toString());
        original=saved;
        area=p.get("focus-area-type");
        advertisedAreas.clear();advertisedAreas.addAll(values(p.get("focus-area-type-values")));
        areas.clear();areas.addAll(areaValues(advertisedAreas,area));
        if(area!=null&&!areas.contains(area))areas.add(0,area);
        boolean hasFlexible=false;for(String value:areas)hasFlexible|=flexible(value);
        pointAvailable=hasFlexible&&p.get("focus-point-x")!=null&&p.get("focus-point-y")!=null;
        try{
            originalSize=driver.spotSize();List<String> advertised=driver.spotSizes();
            if(originalSize!=null&&advertised!=null&&advertised.contains(originalSize))sizes.addAll(advertised);
        }catch(Exception unavailable){log("spot_size_unavailable",root(unavailable).toString());}
        x=clamp(number(p.get("focus-point-x")));y=clamp(number(p.get("focus-point-y")));
        List<String> faces=values(p.get("face-detection-mode-values"));
        face=p.get("face-detection-mode");
        faceAvailable=face!=null&&faces.contains("auto")&&faces.contains("off");
        List<String> skipped=new ArrayList<String>();
        if(remembered.face!=null&&faceAvailable&&!remembered.face.equals(face))
            try{setFace("auto".equals(remembered.face));}catch(Exception e){skipped.add("face");log("focus_restore_skipped","face "+e);}
        if(remembered.area!=null&&areas.contains(remembered.area)&&!remembered.area.equals(area))
            try{
                if(FLEX.equals(remembered.area)&&remembered.x!=Integer.MIN_VALUE){x=remembered.x;y=remembered.y;}
                setArea(remembered.area);
            }catch(Exception e){skipped.add("area");log("focus_restore_skipped","area "+e);}
        else if(FLEX.equals(area)&&pointAvailable&&remembered.x!=Integer.MIN_VALUE&&(remembered.x!=x||remembered.y!=y))
            try{commit(FLEX,remembered.x,remembered.y);}catch(Exception e){skipped.add("point");log("focus_restore_skipped","point "+e);}
        log("focus_open",state()+" areas="+areas+" advertised="+advertisedAreas+" sizes="+sizes+" size="+originalSize+" face_values="+faces+" skipped="+skipped);
    }

    /** The native settings exit restores; null outside a session. */
    Map<String,String> original(){return original==null?null:new LinkedHashMap<String,String>(original);}
    List<String> areas(){return new ArrayList<String>(areas);}
    String area(){return area;}
    boolean faceAvailable(){return faceAvailable;}
    boolean face(){return "auto".equals(face);}
    boolean pointAvailable(){return pointAvailable;}
    boolean editing(){return editing;}
    int x(){return editing?editX:x;}
    int y(){return editing?editY:y;}
    boolean flexible(){return flexible(area);}
    static boolean flexible(String value){return value!=null&&(value.equals(FLEX)||value.startsWith("flex-spot-")||value.equals("expand-flex-spot")||value.equals("expanded-flex-spot"));}

    /** Try the advertised spellings of a UI family before reporting refusal.
     * A transient refusal must not remove a camera-advertised choice. */
    void setArea(String value)throws Exception{
        if(!areas.contains(value))throw new IOException("unsupported focus area "+value);
        List<String> candidates=new ArrayList<String>();candidates.add(value);
        for(String raw:advertisedAreas)if(sameArea(value,raw)&&!candidates.contains(raw))candidates.add(raw);
        StringBuilder failures=new StringBuilder();
        for(String candidate:candidates){
            try{
                commit(candidate,x,y);
                log("focus_area_applied","requested="+value+" written="+candidate+" actual="+area);return;
            }catch(Exception e){
                failures.append(candidate).append(": ").append(root(e)).append("; ");
                Map<String,String> now=null;try{now=driver.read();}catch(Exception ignored){}
                String actual=now==null?null:now.get("focus-area-type");
                if(now!=null&&pointAvailable){x=clamp(number(now.get("focus-point-x")));y=clamp(number(now.get("focus-point-y")));}
                if(actual!=null)area=actual;
                if(sameArea(candidate,actual)){
                    if(!flexible(candidate))return;
                    log("focus_area_point_unapplied",candidate+" "+root(e));
                    throw new IOException("Focus area changed, but AF point was not applied");
                }
            }
        }
        log("focus_area_rejected","requested="+value+" actual="+area+" attempts="+failures+" advertised="+advertisedAreas);
        throw new IOException("Camera refused focus area "+areaLabel(value)+"; still "+areaLabel(area));
    }
    private static Throwable root(Throwable e){while(e.getCause()!=null)e=e.getCause();return e;}
    void setFace(boolean on)throws Exception{
        if(!faceAvailable)throw new IOException("face detection unavailable");
        String value=on?"auto":"off";
        driver.setFaceDetection(value);
        String actual=driver.read().get("face-detection-mode");
        if(!value.equals(actual))throw new IOException("face detection readback "+actual+" expected "+value);
        face=value;
    }
    private void commit(String value,int px,int py)throws Exception{
        Map<String,String> before=driver.read();
        driver.setFocusArea(value,px,py);
        Map<String,String> p=driver.read();
        String problem=verify(value,px,py,before,p);
        if(problem!=null)throw new IOException(problem);
        if(flexible(value)){x=clamp(number(p.get("focus-point-x")));y=clamp(number(p.get("focus-point-y")));}
        area=p.get("focus-area-type");
    }
    /** Null when the camera kept the area and, for a flexible spot, the
     * point. Sony rounds to its AF grid and stops at its own frame edge
     * (which may lie inside -1000..1000), so an axis counts as applied when
     * it was not asked to change, lands near the request, or moved toward
     * it. A point that stayed where it was on every requested axis was not
     * written. */
    static String verify(String area,int px,int py,Map<String,String> before,Map<String,String> after){
        String actual=after.get("focus-area-type");
        if(!sameArea(area,actual))return "focus area readback "+actual+" expected "+area;
        if(!flexible(area))return null;
        int bx=number(before.get("focus-point-x")),by=number(before.get("focus-point-y"));
        int ax=number(after.get("focus-point-x")),ay=number(after.get("focus-point-y"));
        boolean askX=px!=bx,askY=py!=by;
        if(!askX&&!askY)return null;
        boolean okX=!askX||applied(px,bx,ax),okY=!askY||applied(py,by,ay);
        boolean movedAny=(askX&&ax!=bx)||(askY&&ay!=by);
        // One axis pinned at Sony's edge while the other moved is still a
        // committed point.
        if(movedAny&&(okX||okY))return null;
        return "AF point readback "+ax+","+ay+" requested "+px+","+py+" before "+bx+","+by;
    }
    private static boolean applied(int requested,int before,int actual){
        if(Math.abs(actual-requested)<=STEP)return true;
        return requested>before?actual>before:actual<before;
    }

    // ---- point editing ------------------------------------------------------------
    void beginPoint()throws Exception{
        String target=flexible(area)?area:areas.contains(FLEX)?FLEX:null;
        if(target==null)for(String value:areas)if(flexible(value)){target=value;break;}
        beginPoint(target);
    }
    void beginPoint(String target)throws Exception{
        if(!pointAvailable||!areas.contains(target)||!flexible(target))throw new IOException("Flexible AF point unavailable");
        pointBefore=driver.read();sizeBefore=sizes.isEmpty()?null:driver.spotSize();
        editSize=sizeBefore;editArea=target;editing=true;
        try{
            if(!target.equals(pointBefore.get("focus-area-type"))){
                // Activate the area without sending the inactive area's point sentinel.
                driver.activateFocusArea(target);
            }
            Map<String,String> p=driver.read();
            if(!target.equals(p.get("focus-area-type")))throw new IOException("Flexible spot area refused");
            if(inactivePoint(pointBefore)&&!cornerPoint(p)){
                // Recover the camera's hidden saved spot after leaving Wide.
                if(original!=null&&inactivePoint(original))copyPoint(original,p);
                copyPoint(pointBefore,p);
            }
            int px=number(p.get("focus-point-x")),py=number(p.get("focus-point-y"));
            if(inactivePoint(pointBefore)&&cornerPoint(p))px=py=0;
            commit(target,px,py);editX=x;editY=y;
            log("af_point_begin","before_area="+pointBefore.get("focus-area-type")+" before_point="+pointBefore.get("focus-point-x")+","+pointBefore.get("focus-point-y")+" x="+editX+" y="+editY+" size="+editSize);
        }catch(Exception e){
            try{cancelPoint();}catch(Exception restore){log("af_point_cancel_failed",root(restore).toString());}
            throw e;
        }
    }
    private static boolean cornerPoint(Map<String,String> p){return "-1000".equals(p.get("focus-point-x"))&&"-1000".equals(p.get("focus-point-y"));}
    private static boolean inactivePoint(Map<String,String> p){return !flexible(p.get("focus-area-type"))&&cornerPoint(p);}
    private static void copyPoint(Map<String,String> to,Map<String,String> from){to.put("focus-point-x",from.get("focus-point-x"));to.put("focus-point-y",from.get("focus-point-y"));}
    void sizeStep(int direction){
        if(!editing||editSize==null||!FLEX.equals(editArea))return;
        int at=sizes.indexOf(editSize);if(at>=0)editSize=sizes.get(Math.max(0,Math.min(sizes.size()-1,at+direction)));
    }
    String sizeLabel(){
        if(editSize==null||!FLEX.equals(editArea))return "fixed";
        return "small".equals(editSize)?"S":"midium".equals(editSize)?"M":"large".equals(editSize)?"L":editSize;
    }
    /** Preview through native readback so the marker cannot outrun the camera. */
    boolean movePoint(int dx,int dy)throws Exception{
        if(!editing)return false;
        int nx=clamp(editX+dx*STEP),ny=clamp(editY+dy*STEP);
        if(nx==editX&&ny==editY)return false;
        int bx=editX,by=editY;
        try{commit(editArea,nx,ny);}
        catch(Exception e){
            Map<String,String> p=driver.read();
            if(!editArea.equals(p.get("focus-area-type"))||number(p.get("focus-point-x"))!=bx||number(p.get("focus-point-y"))!=by)throw e;
            log("af_point_kept","requested="+nx+","+ny+" actual="+bx+","+by+" "+root(e));return false;
        }
        editX=x;editY=y;
        log("af_point_preview","requested="+nx+","+ny+" actual="+editX+","+editY);
        return editX!=bx||editY!=by;
    }
    void centerPoint()throws Exception{if(editing){commit(editArea,0,0);editX=x;editY=y;}}
    /** On failure editing stays open at the requested point so the user
     * can adjust and confirm again; the detail goes to the log only. */
    void confirmPoint()throws Exception{
        if(!editing)return;
        int rx=editX,ry=editY;
        Map<String,String> previous=driver.read();String previousSize=sizes.isEmpty()?null:driver.spotSize();
        try{
            commit(editArea,rx,ry);
            if(FLEX.equals(editArea)&&editSize!=null&&!editSize.equals(previousSize)){
                driver.spotSize(editSize);
                if(!editSize.equals(driver.spotSize()))throw new IOException("Flexible spot size refused");
                // Some firmware resets the point when changing size.
                commit(editArea,rx,ry);
            }
        }
        catch(Exception e){
            log("af_point_failed","requested="+rx+","+ry+" "+root(e));
            try{
                if(previousSize!=null&&!previousSize.equals(driver.spotSize()))driver.spotSize(previousSize);
                int px=number(previous.get("focus-point-x")),py=number(previous.get("focus-point-y"));
                commit(editArea,px,py);commit(previous.get("focus-area-type"),px,py);
            }catch(Exception restore){log("af_point_rollback_failed",root(restore).toString());throw new IOException("AF point/size failed; rollback could not be verified");}
            throw new IOException("AF point/size not saved; previous setting restored");
        }
        editing=false;
        pointBefore=null;
        log("af_point","requested="+rx+","+ry+" x="+x+" y="+y+" area="+area+" size="+editSize);
    }
    void cancelPoint()throws Exception{
        if(!editing)return;
        Map<String,String> saved=pointBefore;
        if(sizeBefore!=null&&!sizeBefore.equals(driver.spotSize()))driver.spotSize(sizeBefore);
        int px=number(saved.get("focus-point-x")),py=number(saved.get("focus-point-y"));
        if(!inactivePoint(saved))commit(flexible(saved.get("focus-area-type"))?saved.get("focus-area-type"):editArea,px,py);
        commit(saved.get("focus-area-type"),px,py);
        editing=false;pointBefore=null;
        log("af_point_cancel",state());
    }

    static String areaLabel(String value){
        if(value==null)return "--";
        if(value.equals("multi")||value.equals("wide"))return "Wide";
        if(value.equals("zone")||value.equals("local"))return "Zone";
        if(value.equals("center"))return "Centre";
        if(value.equals(FLEX))return "Flexible spot";
        if(value.equals("flex-spot-s"))return "Flexible spot S";
        if(value.equals("flex-spot-m"))return "Flexible spot M";
        if(value.equals("flex-spot-l"))return "Flexible spot L";
        if(value.equals("expand-flex-spot")||value.equals("expanded-flex-spot"))return "Expanded flexible spot";
        return value;
    }
    String state(){return "area="+area+" x="+x+" y="+y+" face="+face+" point="+pointAvailable+" face_available="+faceAvailable;}

    void close()throws Exception{
        editing=false;if(original==null)return;
        Map<String,String> saved=original;original=null;
        Map<String,String> now=driver.read();
        StringBuilder differs=new StringBuilder();
        if(originalSize!=null&&!sizes.isEmpty()&&!originalSize.equals(driver.spotSize())){
            driver.spotSize(originalSize);
            if(!originalSize.equals(driver.spotSize()))differs.append("flexible-spot-size ");
            now=driver.read();
        }
        String savedFace=saved.get("face-detection-mode");
        if(savedFace!=null&&!savedFace.equals(now.get("face-detection-mode"))){
            driver.setFaceDetection(savedFace);
            if(!savedFace.equals(driver.read().get("face-detection-mode")))differs.append("face-detection-mode ");
        }
        String savedArea=saved.get("focus-area-type");
        boolean pointChanged=!inactivePoint(saved)&&saved.get("focus-point-x")!=null&&(!saved.get("focus-point-x").equals(now.get("focus-point-x"))
            ||!saved.get("focus-point-y").equals(now.get("focus-point-y")));
        if(savedArea!=null&&(!savedArea.equals(now.get("focus-area-type"))||pointChanged)){
            int sx=number(saved.get("focus-point-x")),sy=number(saved.get("focus-point-y"));
            // Sony keeps the flexible-spot point while another area is active;
            // put it back first so the native camera's next flexible spot is
            // where the user left it.
            if(pointChanged&&!flexible(savedArea)&&pointAvailable)
                try{String target=areas.contains(FLEX)?FLEX:editArea;driver.setFocusArea(target,sx,sy);}catch(Exception e){log("focus_point_restore_skipped",root(e).toString());}
            driver.setFocusArea(savedArea,sx,sy);
            Map<String,String> after=driver.read();
            if(!sameArea(savedArea,after.get("focus-area-type")))differs.append("focus-area-type ");
            log("focus_close","area="+after.get("focus-area-type")+" point="+after.get("focus-point-x")+","+after.get("focus-point-y")
                +" saved="+savedArea+" "+sx+","+sy);
        }
        if(differs.length()>0)throw new IOException("focus restore differs: "+differs.toString().trim());
    }
}
