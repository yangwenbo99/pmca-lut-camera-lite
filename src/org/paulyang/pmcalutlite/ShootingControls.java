package org.paulyang.pmcalutlite;

import android.hardware.Camera;
import android.os.Handler;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static org.paulyang.pmcalutlite.SonyControlAssignments.*;

/** Camera-worker-owned controls. Native values are session-only, never SD preferences. */
final class ShootingControls {
    interface Host {
        boolean allowed();void panel(ControlPanel panel);void hint(String text);void settings();void display();
        void event(String name,String detail);
        void adjustment(String key);
        void focusHold(boolean active);
    }
    private final Host host;
    private final CameraControlDriver driver;
    private final ManualExposure exposure;
    private final FocusControls focus;
    private final SonyCameraFunctions functions;
    private final SonyControlAssignments assignments=new SonyControlAssignments(CameraInputs.ASSIGNMENTS);
    private final ControlLayout layout=new ControlLayout(CameraInputs.rotary());
    private final CameraFocusMagnifier magnifier;
    private final Boolean physicalDial=CameraInputs.modeDial();
    private boolean exposureReady,focusReady,sharedShutter,menuOpen;
    private Integer lastEv;
    private int pendingMode=-1,lastMode=-1;
    private int token,kind,selected;
    private String key,title,before,editScene;
    private final List<String> choices=new ArrayList<String>();
    private FnSlots fnSlots;
    private boolean returnFn;
    private int fnSelected;
    private boolean[] fnEnabled;
    private String[] fnLabels;
    private boolean holdPublished;

    ShootingControls(Object cameraEx,Camera camera,Handler work,boolean partial,final Host host){
        this.host=host;driver=new CameraControlDriver(cameraEx,camera);driver.partialParameters(partial);
        exposure=new ManualExposure(driver,new ManualExposure.Log(){public void log(String name,String value){host.event(name,value);}});
        focus=new FocusControls(driver,new FocusControls.Log(){public void log(String name,String value){host.event(name,value);}});
        functions=new SonyCameraFunctions(driver);
        magnifier=new CameraFocusMagnifier(cameraEx,camera,work,new CameraFocusMagnifier.Host(){
            public boolean allowed(){return host.allowed()&&kind==0&&!menuOpen;}
            public void changed(boolean active,int ratio,int x,int y){host.event("magnifier","active="+active+" ratio="+ratio+" x="+x+" y="+y);}
            public void failed(String operation,Exception error){failure(operation,error);}
        });
    }
    void open(){
        // Empty Memory objects deliberately import no previous app/session values.
        try{exposure.open(new ManualExposure.Memory(),Boolean.TRUE.equals(physicalDial));exposureReady=true;}
        catch(Exception e){failure("exposure_open",e);}
        try{focus.open(new FocusControls.Memory());focusReady=true;}catch(Exception e){failure("focus_open",e);}
        try{magnifier.open();}catch(Exception e){host.event("magnifier_unavailable",CameraSession.cause(e).toString());}
        pendingMode=Boolean.TRUE.equals(physicalDial)?CameraInputs.dialPosition():-1;
    }
    private void failure(String operation,Exception e){host.event("control_error",operation+" "+CameraSession.cause(e));host.hint(operation+": "+CameraSession.cause(e).getMessage());}
    boolean editing(){return kind!=0||menuOpen;}
    void release(int physical){
        functions.released(physical);
        if(host.allowed())try{flushFunctions();}catch(Exception e){failure("release",e);}
    }
    private void flushFunctions()throws Exception{try{functions.flush();}finally{publishHold();}}
    private void publishHold(){boolean held=functions.focusHeld();if(held!=holdPublished){holdPublished=held;host.focusHold(held);}}
    void mode(int physical){
        // Notifications are not software selection commands on a dial-less body.
        if(!Boolean.TRUE.equals(physicalDial)){host.event("mode_notification_ignored","key="+physical+" physical_dial="+physicalDial);return;}
        pendingMode=physical;if(host.allowed())try{flush();}catch(Exception e){failure("mode",e);}
    }
    void flush()throws Exception{
        if(!host.allowed())return;
        flushFunctions();
        if(!exposureReady)return;
        int position=Boolean.TRUE.equals(physicalDial)?CameraInputs.dialPosition():-1;
        if(pendingMode>=0){
            ManualExposure.Mode selection=ControlLayout.selectionMode(pendingMode);
            if(selection!=null){cancelEditor();magnifier.stop();exposure.selectMode(selection);pendingMode=-1;}
            else{
                if(ControlLayout.dialMode(pendingMode)!=null||(pendingMode>=534&&pendingMode<=551))position=pendingMode;
                pendingMode=-1;
            }
        }
        if(position>=0&&position!=lastMode){
            cancelEditor();magnifier.stop();exposure.follow(ControlLayout.dialMode(position),ControlLayout.dialName(position));lastMode=position;
        }else if(!exposure.scene(exposure.mode()).equals(driver.read().get("scene-mode"))){cancelEditor();magnifier.stop();exposure.sync();}
        Integer ev=evPosition(CameraInputs.status(EV_DIAL));
        if(ev!=null){exposure.followEvDial(ev,lastEv!=null&&!ev.equals(lastEv));lastEv=ev;}
    }
    void menu(boolean open){menuOpen=open;}
    void shutter(boolean down)throws Exception{magnifier.shutter(down);}
    boolean magnified(){return magnifier.active();}
    void magnifierKey(int physical)throws Exception{
        if(physical==514||physical==4){magnifier.stop();return;}
        if(physical==232){magnifier.next();return;}
        int direction=ControlLayout.direction(physical);
        if(direction!=0){boolean horizontal=ControlLayout.input(physical)==ControlLayout.Input.DIAL2;magnifier.move(horizontal?direction:0,horizontal?0:direction);}
        else magnifier.move(physical==105?-1:physical==106?1:0,physical==103?-1:physical==108?1:0);
    }
    void key(int physical,int repeat,int uiToken)throws Exception{
        key(physical,repeat,uiToken,1);
    }
    void key(int physical,int repeat,int uiToken,int count)throws Exception{
        if(!host.allowed())return;
        if(physical==520){if(repeat==0)edit("fn",uiToken);return;}
        if(physical==EV_DIAL){host.adjustment("ev");flush();return;}
        if(magnified()&&(physical==232||physical==103||physical==108||physical==105||physical==106||ControlLayout.input(physical)!=null)){
            if(physical==232&&repeat>0)return;
            for(int i=0;i<count;i++)magnifierKey(physical);return;
        }
        flush();
        int mode=exposureReady?exposure.mode().ordinal():NativeBindings.mode(driver.read().get("scene-mode"));
        if(mode<0){host.hint("Shooting controls require P/A/S/M");return;}
        int function=assignments.resolve(physical,ManualExposure.Mode.values()[mode]);
        host.event("native_control_key","key="+physical+" function="+function+" mode="+mode);
        if(function==UNAVAILABLE&&ControlLayout.input(physical)!=null&&exposureReady){
            stepAction(layout.action(exposure.mode(),ControlLayout.input(physical),sharedShutter),ControlLayout.direction(physical)*count);return;
        }
        if(function==ISO&&ControlLayout.input(physical)!=null){step("iso-sensitivity",ControlLayout.direction(physical)*count);return;}
        if(repeat>0&&!repeatable(function))return;
        if(ControlLayout.input(physical)==null&&repeat==0)functions.pressed(physical,function);
        if(SonyCameraFunctions.momentary(function)){functions.hold(physical,function,true);flushFunctions();return;}
        switch(function){
            case NONE:return;
            case SETTINGS:menuOpen=true;host.settings();return;
            case DISP:host.display();return;
            case AEL_TOGGLE:case AFMF_TOGGLE:functions.toggle(function);flushFunctions();return;
            case PROGRAM_PLUS:case PROGRAM_MINUS:host.adjustment("program");for(int i=0;i<count;i++)functions.programShift(function==PROGRAM_PLUS?1:-1);return;
            case TV_AV:sharedShutter=!sharedShutter;host.hint(sharedShutter?"Shared dial: shutter":"Shared dial: aperture");return;
            case TV_AV_PLUS:case TV_AV_MINUS:step(sharedShutter?"shutter":"aperture",function==TV_AV_PLUS?count:-count);return;
            case AP_PLUS:case AP_MINUS:step("aperture",function==AP_PLUS?count:-count);return;
            case TV_PLUS:case TV_MINUS:step("shutter",function==TV_PLUS?count:-count);return;
            case EV_PLUS:case EV_MINUS:step("ev",function==EV_PLUS?count:-count);return;
            case ISO_PLUS:case ISO_MINUS:step("iso-sensitivity",function==ISO_PLUS?count:-count);return;
            case ISO:edit("iso-sensitivity",uiToken);return;
            case WB:edit("whitebalance",uiToken);return;
            case EV:edit("ev",uiToken);return;
            case MODE:edit("scene-mode",uiToken);return;
            case FOCUS_MODE:edit("focus-mode",uiToken);return;
            case FOCUS_AREA:edit("focus-area-type",uiToken);return;
            case FACE:edit("face-detection-mode",uiToken);return;
            case METERING:edit("metering-mode",uiToken);return;
            case FLASH:edit("flash-mode",uiToken);return;
            case FLASH_EV:edit("flash-compensation",uiToken);return;
            case MAGNIFY:magnifier.next();return;
            case FOCUS_SET:
                String focusMode=driver.read().get("focus-mode");
                if("manual".equals(focusMode)||"dmf".equals(focusMode))magnifier.next();else edit("focus-point",uiToken);
                return;
            case ENTER:case 1029:edit("focus-point",uiToken);return;
            case 1036:host.hint("LUT capture currently uses single-shot drive mode");return;
            default:host.hint("Native function unavailable or unsupported: "+function);
        }
    }
    private void requireExposure(){if(!exposureReady)throw new IllegalStateException("Exposure controls unavailable; check camera readback");}
    private void step(String value,int direction)throws Exception{
        requireExposure();ControlLayout.Action action="aperture".equals(value)?ControlLayout.Action.APERTURE:
            "shutter".equals(value)?ControlLayout.Action.SHUTTER:"ev".equals(value)?ControlLayout.Action.EV:ControlLayout.Action.ISO;
        stepAction(action,direction);
    }
    private void stepAction(ControlLayout.Action action,int direction)throws Exception{
        ManualExposure.Mode mode=exposure.mode();
        if(action==ControlLayout.Action.APERTURE&&(mode==ManualExposure.Mode.A||mode==ManualExposure.Mode.M))host.adjustment("aperture");
        else if(action==ControlLayout.Action.SHUTTER&&(mode==ManualExposure.Mode.S||mode==ManualExposure.Mode.M))host.adjustment("shutter");
        else if(action==ControlLayout.Action.ISO)host.adjustment("iso-sensitivity");
        else if(action==ControlLayout.Action.EV&&exposure.evAvailable()&&!exposure.evDialOwnsValue())host.adjustment("ev");
        exposure.step(action,direction);
    }
    void edit(String requested,int uiToken)throws Exception{
        if(!host.allowed())throw new IllegalStateException("Camera is busy");
        if(kind!=0&&token==uiToken)return; // A second queued button pulse must not cancel its own editor.
        cancelEditor();magnifier.stop();flush();
        if("fn".equals(requested)){
            token=uiToken;fnSlots=FnSlots.read();fnSelected=0;host.event("fn_slots",fnSlots.diagnostic());showFn();return;
        }
        if("magnifier".equals(requested)){magnifier.next();host.panel(ControlPanel.closed(uiToken,"Focus magnifier active; half-press exits"));return;}
        List<String> values=new ArrayList<String>();int type=ControlPanel.LIST;String current;
        if("aperture".equals(requested)||"shutter".equals(requested)||"ev".equals(requested)){
            requireExposure();exposure.refresh();ManualExposure.Mode m=exposure.mode();
            if("aperture".equals(requested)&&m!=ManualExposure.Mode.A&&m!=ManualExposure.Mode.M)throw new IllegalStateException("Aperture needs A or M mode");
            if("shutter".equals(requested)&&m!=ManualExposure.Mode.S&&m!=ManualExposure.Mode.M)throw new IllegalStateException("Shutter needs S or M mode");
            if("ev".equals(requested)&&(!exposure.evAvailable()||exposure.evDialOwnsValue()))throw new IllegalStateException("EV is controlled by the marked dial or unavailable in this mode");
            type=ControlPanel.STEP;current=rawValue(requested);
        }else if("scene-mode".equals(requested)){
            requireExposure();if(!Boolean.FALSE.equals(physicalDial))throw new IllegalStateException("Use the camera's mode dial; dial-less capability not confirmed");
            for(ManualExposure.Mode m:ManualExposure.Mode.values())if(exposure.supports(m))values.add(exposure.scene(m));
            current=driver.read().get(requested);
        }else if("iso-sensitivity".equals(requested)){
            requireExposure();for(Integer iso:exposure.isoValues())values.add(iso.toString());current=driver.read().get(requested);
        }else if("whitebalance".equals(requested)){
            requireExposure();values.addAll(exposure.whiteBalanceValues());current=driver.read().get(requested);
        }else if("focus-area-type".equals(requested)){
            if(!focusReady)throw new IllegalStateException("Focus area unavailable");values.addAll(focus.areas());current=focus.area();
        }else if("focus-point".equals(requested)){
            if(!focusReady||!focus.pointAvailable())throw new IllegalStateException("Flexible AF point unavailable");
            type=ControlPanel.POINT;current="";focus.beginPoint();
        }else if("face-detection-mode".equals(requested)){
            if(!focusReady||!focus.faceAvailable())throw new IllegalStateException("Face priority unavailable");
            values.add("off");values.add("auto");current=focus.face()?"auto":"off";
        }else{values.addAll(functions.values(requested));current=functions.value(requested);}
        if(type==ControlPanel.LIST&&(values.isEmpty()||current==null))throw new IllegalStateException("Setting not advertised by this camera: "+requested);
        key=requested;title=label(requested);before=current;editScene=driver.read().get("scene-mode");choices.clear();choices.addAll(values);
        selected=Math.max(0,choices.indexOf(current));
        if("focus-area-type".equals(requested))for(int i=0;i<choices.size();i++)if(FocusControls.sameArea(choices.get(i),current)){selected=i;break;}
        token=uiToken;kind=type;publish("Highlight then OK to apply; MENU cancels");
    }
    static String label(String key){
        if("aperture".equals(key))return "Aperture";if("shutter".equals(key))return "Shutter speed";
        if("ev".equals(key))return "Exposure compensation";if("scene-mode".equals(key))return "Exposure mode";
        if("iso-sensitivity".equals(key))return "ISO";if("whitebalance".equals(key))return "White balance";
        if("focus-mode".equals(key))return "Focus mode";if("focus-area-type".equals(key))return "Focus area";
        if("focus-point".equals(key))return "AF point";if("face-detection-mode".equals(key))return "Face priority";
        if("metering-mode".equals(key))return "Metering";if("flash-mode".equals(key))return "Flash mode";
        if("flash-compensation".equals(key))return "Flash compensation";return key;
    }
    private String rawValue(String value){Map<String,String> p=driver.read();return "shutter".equals(value)?p.get("shutter-speed-nume")+"/"+p.get("shutter-speed-deno"):p.get("ev".equals(value)?"exposure-compensation":value);}
    void action(int uiToken,int action,int count)throws Exception{
        if(kind==0||token!=uiToken||!host.allowed())return;
        if(action==MenuKeys.BACK){boolean back=returnFn;returnFn=false;cancelEditor(back);if(back)showFn();return;}
        if(kind==ControlPanel.GRID){
            if(action==MenuKeys.OK){
                if(!fnEnabled[fnSelected]){host.hint("This Fn entry is unavailable in the app");return;}
                kind=0;
                try{edit(fnSlots.key(fnSelected),uiToken);returnFn=true;}
                catch(Exception e){showFn();throw e;}
            }else{
                int step=action==MenuKeys.UP?-6:action==MenuKeys.DOWN?6:action==MenuKeys.LEFT||action==ControlPanel.PREVIOUS?-1:action==MenuKeys.RIGHT||action==ControlPanel.NEXT?1:0;
                if(fnSlots.size()<=6&&(action==MenuKeys.UP||action==MenuKeys.DOWN))step=0;
                fnSelected=Math.max(0,Math.min(fnSlots.size()-1,fnSelected+step*Math.max(1,count)));publishFn();
            }
            return;
        }
        if(action==MenuKeys.OK){
            String requested=kind==ControlPanel.LIST?choices.get(selected):rawValue(key);
            if(kind==ControlPanel.LIST&&"focus-area-type".equals(key)&&FocusControls.flexible(requested)&&focus.pointAvailable()){
                focus.beginPoint(requested);kind=ControlPanel.POINT;publish("Arrows: position; rotary: size; OK applies; Back cancels");return;
            }
            if(kind==ControlPanel.LIST)apply(requested);else if(kind==ControlPanel.POINT)focus.confirmPoint();else exposure.refresh();
            host.event("control_confirm","key="+key+" requested="+requested+" actual="+(kind==ControlPanel.POINT?focus.state():current()));
            kind=0;if(returnFn){returnFn=false;showFn();}else host.panel(ControlPanel.closed(token,"Applied; camera readback refreshed"));return;
        }
        count=Math.max(1,count);
        if(kind==ControlPanel.LIST){
            int step=action==MenuKeys.UP?-count:action==MenuKeys.DOWN?count:action==MenuKeys.LEFT?-5*count:action==MenuKeys.RIGHT?5*count:0;
            selected=Math.max(0,Math.min(choices.size()-1,selected+step));
        }else if(kind==ControlPanel.POINT){
            if(action==ControlPanel.NEXT||action==ControlPanel.PREVIOUS)focus.sizeStep(action==ControlPanel.NEXT?count:-count);
            else focus.movePoint(action==MenuKeys.LEFT?-count:action==MenuKeys.RIGHT?count:0,action==MenuKeys.UP?-count:action==MenuKeys.DOWN?count:0);
        }else{
            step(key,(action==MenuKeys.LEFT||action==MenuKeys.DOWN)?-count:count);
        }
        publish(kind==ControlPanel.STEP?"Preview applied; OK keeps it, MENU restores previous value":"Selection only; OK applies, MENU cancels");
    }
    void select(int uiToken,int index)throws Exception{
        if(kind==ControlPanel.GRID&&token==uiToken&&index>=0&&index<fnSlots.size()){fnSelected=index;action(uiToken,MenuKeys.OK,1);return;}
        if(kind!=ControlPanel.LIST||token!=uiToken||index<0||index>=choices.size())return;
        selected=index;action(uiToken,MenuKeys.OK,1);
    }
    private void apply(String value)throws Exception{
        if("scene-mode".equals(key))exposure.selectMode(exposure.fromScene(value));
        else if("iso-sensitivity".equals(key))exposure.setIso(Integer.parseInt(value));
        else if("whitebalance".equals(key))exposure.setWhiteBalance(value);
        else if("focus-area-type".equals(key))focus.setArea(value);
        else if("face-detection-mode".equals(key))focus.setFace("auto".equals(value));
        else functions.set(key,value);
    }
    private String current()throws Exception{
        if(kind==ControlPanel.POINT)return "Point "+focus.x()+", "+focus.y()+" / size "+focus.sizeLabel();
        if("ev".equals(key))return exposure.compensationLabel();
        if("shutter".equals(key)||"aperture".equals(key))return rawValue(key);
        return functions.value(key);
    }
    private void publish(String message)throws Exception{
        if(kind==ControlPanel.GRID){publishFn();return;}
        if(kind==ControlPanel.POINT&&!message.startsWith("Not confirmed:"))message="Arrows: native point preview; rotary: size "+focus.sizeLabel()+"; OK keeps; Back restores";
        String[] labels=new String[choices.size()];
        for(int i=0;i<labels.length;i++){
            String value=choices.get(i);
            labels[i]="whitebalance".equals(key)?ManualExposure.whiteBalanceLabel(value):"focus-area-type".equals(key)?FocusControls.areaLabel(value):
                "iso-sensitivity".equals(key)?ManualExposure.isoLabel(Integer.parseInt(value)):"scene-mode".equals(key)?exposure.fromScene(value).name():driver.settingLabel(key,value);
        }
        host.panel(new ControlPanel(token,kind,title,current(),message,labels,selected,focus.x(),focus.y(),new boolean[labels.length],focus.sizeLabel()));
    }
    void editorFailed(Exception e){failure("setting",e);if(kind!=0)try{publish("Not confirmed: "+CameraSession.cause(e).getMessage());}catch(Exception ignored){}}
    void refreshEditor(int uiToken)throws Exception{if(kind==ControlPanel.STEP&&token==uiToken)publish("Camera readback; OK keeps it, MENU restores previous value");}
    void cancelEditor()throws Exception{
        returnFn=false;cancelEditor(false);
    }
    private void cancelEditor(boolean silent)throws Exception{
        if(kind==0)return;
        if(kind==ControlPanel.STEP&&editScene.equals(driver.read().get("scene-mode"))){
            if("aperture".equals(key))exposure.moveAperture(before);
            else if("shutter".equals(key))exposure.moveShutter(before);
            else exposure.step(ControlLayout.Action.EV,Integer.parseInt(before)-Integer.parseInt(rawValue("ev")));
            exposure.refresh();
        }
        focus.cancelPoint();kind=0;if(!silent)host.panel(ControlPanel.closed(token,"Selection canceled"));
    }
    private void showFn()throws Exception{
        kind=ControlPanel.GRID;
        Map<String,String> snapshot=driver.read();
        String[] labels=new String[fnSlots.size()];fnEnabled=new boolean[labels.length];
        for(int i=0;i<labels.length;i++){
            labels[i]=fnSlots.label(i);String setting=fnSlots.key(i);
            if(setting==null)continue;
            try{
                String value=snapshot.get(setting);
                boolean available=value!=null;
                if("focus-area-type".equals(setting)){available=focusReady&&!focus.areas().isEmpty();value=FocusControls.areaLabel(focus.area());}
                else if("iso-sensitivity".equals(setting)){available=exposureReady&&!exposure.isoValues().isEmpty();value=ManualExposure.isoLabel(exposure.iso());}
                else if("whitebalance".equals(setting)){available=exposureReady&&!exposure.whiteBalanceValues().isEmpty();value=ManualExposure.whiteBalanceLabel(value);}
                else if("ev".equals(setting)){available=exposureReady&&exposure.evAvailable()&&!exposure.evDialOwnsValue();value=exposure.compensationLabel();}
                else if("scene-mode".equals(setting)){available=exposureReady&&Boolean.FALSE.equals(physicalDial);}
                else if("focus-mode".equals(setting)||"flash-compensation".equals(setting)){value=functions.value(setting);available=value!=null&&!functions.values(setting).isEmpty();if(value!=null)value=driver.settingLabel(setting,value);}
                else available=value!=null&&snapshot.get(setting+"-values")!=null;
                fnEnabled[i]=available;if(value!=null)labels[i]+="\n"+value;
            }catch(Exception unavailable){}
        }
        fnLabels=labels;publishFn();
    }
    private void publishFn(){
        host.panel(new ControlPanel(token,kind,"Fn",fnSlots.nativeLayout?"Camera layout":"App layout",
            "Arrows / rotary: select; OK: edit; grey entries unavailable",fnLabels,fnSelected,0,0,fnEnabled));
    }
    void dismiss(int uiToken)throws Exception{if(kind!=0&&token==uiToken)cancelEditor();}
    void close(){
        // Try each independent owner even if another restore fails.
        try{magnifier.close();}catch(Exception e){failure("magnifier_close",e);}
        try{functions.close();}catch(Exception e){failure("native_controls_restore",e);}
        publishHold();
        try{focus.close();}catch(Exception e){failure("focus_restore",e);}
        try{exposure.close();}catch(Exception e){failure("exposure_restore",e);}
        kind=0;
    }
}
