package family.kidscontrol;

/** All durations are milliseconds; window boundaries are local minutes after midnight. */
class Rules {
    long used, last;
    int bonus;
    String day="";
    boolean counting;

    void tick(String today,long elapsed,boolean watching){
        if(!day.equals(today)){
            day=today;
            used=bonus=0;
        }else if(counting){
            used+=Math.max(0,elapsed-last);
        }
        last=elapsed;
        counting=watching;
    }
    long left(int minutes){
        return Math.max(0,(minutes+bonus)*60000L-used);
    }
    String reason(String mode,int now,int start,int end,int limit){
        if(mode.equals("off"))return "";
        if(mode.equals("paused"))return "Paused by parent";
        if(now<start)return "Before viewing hours";
        if(now>=end)return "Bedtime";
        return left(limit)==0?"Time’s up":"";
    }
}
