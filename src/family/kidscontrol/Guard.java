package family.kidscontrol;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

public class Guard extends AccessibilityService {
    @Override protected void onServiceConnected(){
        Hub.get(this).guard=this;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(event.getPackageName()!=null){
            Hub.get(this).foreground(event.getPackageName().toString());
        }
    }
    @Override public void onInterrupt(){}
    @Override public void onDestroy(){
        Hub hub=Hub.get(this);
        if(hub.guard==this){
            hub.foreground("");
            hub.guard=null;
        }
        super.onDestroy();
    }
}
