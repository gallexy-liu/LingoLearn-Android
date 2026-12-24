package com.gallexy.lingolearn;
/** SM-2-style schedule, using calendar day numbers rather than wall-clock duration. */
public final class Review {
    public final int repetitions, interval, due;
    public final double ease;
    public Review(int r,int i,int d,double e){repetitions=r;interval=i;due=d;ease=e;}
    public static Review fresh(){return new Review(0,0,0,2.5);}
    public Review grade(int q,int today){
        if(q<0||q>5) throw new IllegalArgumentException("grade");
        double nextEase=Math.max(1.3,ease+0.1-(5-q)*(0.08+(5-q)*0.02));
        int r=q<3?0:repetitions+1;
        int next=q<3?1:r==1?1:r==2?6:Math.min(3650,Math.max(1,(int)Math.round(interval*ease)));
        return new Review(r,next,today+next,nextEase);
    }
}
