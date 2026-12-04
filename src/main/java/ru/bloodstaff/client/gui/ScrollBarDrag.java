package ru.bloodstaff.client.gui;
/** Shared scrollbar geometry and pointer capture, in the containing panel's logical coordinates. */
public final class ScrollBarDrag {
    private double x,y,width,height,thumb,value,maximum,grab;
    private boolean visible,active;
    public void configure(double x,double y,double width,double height,double minThumb,double value,double maximum) {
        this.x=x;this.y=y;this.width=width;this.height=Math.max(1,height);this.maximum=Math.max(0,maximum);
        this.value=Math.clamp(value,0,this.maximum);
        thumb=Math.min(this.height,Math.max(minThumb,this.height*this.height/(this.height+this.maximum)));
        visible=this.maximum>0 && this.height>thumb;
        if(!visible)active=false;
    }
    public void hide(){visible=false;}
    public double thumbTop(){return y+(height-thumb)*value/Math.max(1,maximum);}
    public double thumbHeight(){return thumb;}
    public double value(){return value;}
    public double maximum(){return maximum;}
    public boolean active(){return active;}
    public boolean press(double mx,double my){
        if(!visible||mx<x-5||mx>x+width+5||my<y||my>y+height)return false;
        double top=thumbTop();grab=my>=top&&my<=top+thumb?my-top:thumb/2;
        active=true;drag(my);return true;
    }
    public boolean drag(double my){
        if(!active||!visible){active=false;return false;}
        value=Math.clamp((my-y-grab)/Math.max(1,height-thumb)*maximum,0,maximum);return true;
    }
    public boolean release(){boolean was=active;active=false;return was;}
}
