package com.gallexy.lingolearn;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    static final String[] BOOK_KEYS={"high_school","gre"}, BOOK_NAMES={"高中英语","GRE"};
    static final String[] TAB_NAMES={"首页","词库","统计","设置"};
    static class Word {
        final String id,w,ph,zh,en,example,source,author,sentenceId;
        Word(JSONObject o){w=o.optString("word"); id=o.optString("id",w.toLowerCase(Locale.ROOT)); ph=o.optString("phonetic");zh=o.optString("zh");en=o.optString("en");example=o.optString("example");source=o.optString("source");author=o.optString("author");sentenceId=o.optString("sentence_id");}
        JSONObject json() {try {return new JSONObject().put("id",id).put("word",w).put("phonetic",ph).put("zh",zh).put("en",en).put("example",example).put("source",source).put("author",author).put("sentence_id",sentenceId);}catch(JSONException e){throw new IllegalStateException(e);}}
        static Word edited(Word old,String word,String ph,String zh,String en,String example){
            try {
                boolean same=old!=null&&old.example.equals(example);
                return new Word(new JSONObject().put("id",old==null?"custom-"+UUID.randomUUID():old.id).put("word",word).put("phonetic",ph).put("zh",zh).put("en",en).put("example",example)
                   .put("source",same?old.source:example.isEmpty()?"":"custom").put("author",same?old.author:"").put("sentence_id",same?old.sentenceId:""));
            }catch(JSONException e){throw new IllegalStateException(e);}
        }
    }
    final ArrayList<Word>[] books=new ArrayList[]{new ArrayList<Word>(),new ArrayList<Word>()};
    SharedPreferences prefs; int book=0,tab=0;
    LinearLayout root,body; FrameLayout mount;
    int bg,ink,muted,paper,accent,light,line,bad,navColor;
    TextToSpeech tts; boolean speechReady=false; boolean dark=false;
    boolean busy=false;
    ArrayList<Word> round=new ArrayList<>(), wrong=new ArrayList<>();
    int at=0, known=0, missed=0, stars=0;
    boolean flipped=false, answered=false;
    String roundMode="", quizMode="混合练习";
    int quizCount=10, quizSeconds=20, right=0, questionToken=0, type=0;
    long quizStarted=0; CountDownTimer timer; TextView timeLabel;
    Random rng=new Random();
    int day(){Calendar c=Calendar.getInstance();return (int)(c.getTimeInMillis()/86400000L+(c.get(Calendar.ZONE_OFFSET)+c.get(Calendar.DST_OFFSET))/86400000.0);}
    int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+0.5f);}
    int color(String s){return Color.parseColor(s);}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        prefs=getSharedPreferences("lingo_progress_v1",MODE_PRIVATE);
        book=Math.min(1,Math.max(0,prefs.getInt("book",0)));
        palette();
        tts=new TextToSpeech(this,status->{speechReady=status==TextToSpeech.SUCCESS;if(speechReady&&tts!=null)tts.setLanguage(locale());});
        mount=new FrameLayout(this);setContentView(mount);
        if(Build.VERSION.SDK_INT>=23)mount.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in.consumeSystemWindowInsets();
        });
        mount.setBackgroundColor(bg);
        TextView loading=text("词途  ·  正在载入词库…",20,ink);loading.setGravity(Gravity.CENTER);mount.addView(loading,new FrameLayout.LayoutParams(-1,-1));
        new Thread(()->{try{
            for(int b=0;b<2;b++){try(InputStream in=getAssets().open(BOOK_KEYS[b]+".json")){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
                JSONArray arr=new JSONArray(out.toString("UTF-8"));for(int i=0;i<arr.length();i++)books[b].add(new Word(arr.getJSONObject(i)));
                applyEdits(b);
            }}
            runOnUiThread(()->{if(!isFinishing())home();});
        }catch(Exception e){runOnUiThread(()->loading.setText("无法读取词库，请重新安装应用。"));}}, "load-words").start();
    }
    Locale locale(){return prefs.getBoolean("uk",false)?Locale.UK:Locale.US;}
    void speak(Word w){speakText(w.w);}
    void speakText(String phrase){
        if(phrase.trim().isEmpty())return;
        if(!speechReady||tts==null){toast("系统语音暂未就绪，请安装或启用英语文字转语音。");return;}
        int r=tts.setLanguage(locale());if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED){toast("请在系统设置中下载英语语音包。");return;}
        tts.speak(phrase,TextToSpeech.QUEUE_FLUSH,null,"phrase");
    }
    void autoSpeak(Word w){if(prefs.getBoolean("auto",false))speak(w);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void palette(){
        String theme=prefs==null?"system":prefs.getString("theme","system");
        dark=theme.equals("dark")||(theme.equals("system")&&(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        bg=color(dark?"#171E1B":"#F5F4EE");paper=color(dark?"#232D28":"#FFFFFF");ink=color(dark?"#F1F5EA":"#1F332B");muted=color(dark?"#ABBDB3":"#66796D");accent=color(dark?"#A9D4BA":"#426B5B");light=color(dark?"#34463E":"#E1EDE2");line=color(dark?"#3E5147":"#E4E8E1");bad=color(dark?"#F2A9A0":"#AC4B44");
        navColor=bg;getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
    }
    TextView text(String s,float size,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);t.setLineSpacing(dp(3),1);return t;}
    TextView bold(String s,float size,int c){TextView t=text(s,size,c);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    GradientDrawable shape(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void pad(View v,int a,int b,int c,int d){v.setPadding(dp(a),dp(b),dp(c),dp(d));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void gap(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    void weight(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);l.addView(v,p);}
    LinearLayout panel(LinearLayout l){LinearLayout card=col();card.setBackground(shape(paper,22));pad(card,18,17,18,17);add(l,card);gap(l,12);return card;}
    TextView button(String title,boolean primary,Runnable action){TextView b=bold(title,15,primary?(dark?color("#172A20"):Color.WHITE):accent);b.setGravity(Gravity.CENTER);b.setBackground(shape(primary?accent:light,14));pad(b,12,14,12,14);b.setMinHeight(dp(48));b.setOnClickListener(v->action.run());b.setFocusable(true);return b;}
    void link(LinearLayout l,String title,boolean pri,Runnable a){add(l,button(title,pri,a));gap(l,9);}
    void header(String kicker,String title,String sub){
        add(body,bold(kicker,12,accent));gap(body,5);add(body,bold(title,31,ink));if(!sub.isEmpty()){gap(body,5);add(body,text(sub,14,muted));}gap(body,20);
    }
    void start(int t,boolean nav){
        cancelTimer();tab=t;palette();mount.removeAllViews();mount.setBackgroundColor(bg);
        root=col();root.setBackgroundColor(bg);mount.addView(root,new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);
        body=col();pad(body,20,22,20,20);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(nav){LinearLayout bar=row();pad(bar,8,6,8,8);bar.setBackgroundColor(paper);
            for(int i=0;i<TAB_NAMES.length;i++){final int idx=i;TextView b=bold(TAB_NAMES[i],14,i==t?accent:muted);b.setGravity(Gravity.CENTER);pad(b,8,14,8,14);if(i==t)b.setBackground(shape(light,12));b.setOnClickListener(v->navigate(idx));weight(bar,b);}add(root,bar);}
    }
    void navigate(int t){busy=false;if(t==0)home();else if(t==1)library("",false);else if(t==2)stats();else settings();}
    void backLink(Runnable r){link(body,"‹  返回",false,r);}
    String key(Word w){return "p:"+book+":"+w.id;}
    String editPrefix(int b){return "edit:"+b+":";}
    void applyEdits(int b){
        LinkedHashMap<String,Word> map=new LinkedHashMap<>();
        for(Word w:books[b])map.put(w.id,w);
        String prefix=editPrefix(b);
        for(Map.Entry<String,?> entry:prefs.getAll().entrySet()){
            if(!entry.getKey().startsWith(prefix)||!(entry.getValue() instanceof String))continue;
            String id=entry.getKey().substring(prefix.length());
            String data=(String)entry.getValue();
            if(data.equals("deleted")){map.remove(id);continue;}
            try{Word w=new Word(new JSONObject(data));if(id.equals(w.id))map.put(id,w);}catch(JSONException ignored){}
        }
        books[b].clear();books[b].addAll(map.values());
    }
    void saveEdit(Word old,Word w){
        prefs.edit().putString(editPrefix(book)+w.id,w.json().toString()).apply();
        if(old==null)books[book].add(w);else{int index=books[book].indexOf(old);if(index>=0)books[book].set(index,w);}
    }
    void deleteWord(Word w){prefs.edit().putString(editPrefix(book)+w.id,"deleted").apply();books[book].remove(w);}
    void examplePanel(LinearLayout c,Word w){
        gap(c,14);add(c,bold("EXAMPLE / 例句",12,accent));
        if(w.example.isEmpty()){add(c,text("暂无例句；可在词库详情中手动补充。",14,muted));return;}
        add(c,text(w.example,17,ink));gap(c,6);
        link(c,"🔊 朗读例句",false,()->speakText(w.example));
        if(w.source.equals("tatoeba")){
            TextView sourceLabel=text("Tatoeba · "+w.author+" · #"+w.sentenceId+" · CC BY 2.0 FR",11,muted);
            if(w.sentenceId.matches("[0-9]+"))sourceLabel.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://tatoeba.org/en/sentences/show/"+w.sentenceId)));}catch(Exception ignored){}});
            add(c,sourceLabel);
        }else if(w.source.equals("wordnet"))add(c,text("来源：Princeton WordNet 3.0",11,muted));
        else if(w.source.equals("custom"))add(c,text("自定义例句",11,muted));
    }
    EditText field(LinearLayout c,String label,String initial,boolean single){
        add(c,bold(label,15,accent));EditText edit=new EditText(this);edit.setTextColor(ink);edit.setHintTextColor(muted);edit.setSingleLine(single);
        if(!single)edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setText(initial);add(c,edit);gap(c,10);return edit;
    }
    void editWord(Word old,String q,boolean fav){
        busy=false;start(1,false);backLink(()->{if(old==null)library(q,fav);else wordDetail(old,q,fav);});
        header("EDIT / "+BOOK_NAMES[book],old==null?"新增单词":"编辑单词","修改仅保存在这台手机，不影响内置词库原文件。");
        LinearLayout c=panel(body);
        EditText spelling=field(c,"英文单词（必填）",old==null?"":old.w,true);
        EditText phonetic=field(c,"音标",old==null?"":old.ph,true);
        EditText meaning=field(c,"中文释义（必填）",old==null?"":old.zh,false);
        EditText english=field(c,"英文释义",old==null?"":old.en,false);
        EditText example=field(c,"英文例句",old==null?"":old.example,false);
        link(c,"🔊 试听例句",false,()->speakText(example.getText().toString()));
        link(body,"保存",true,()->{
            String word=spelling.getText().toString().trim(),zh=meaning.getText().toString().trim();
            if(word.isEmpty()||zh.isEmpty()){toast("英文单词和中文释义不能为空。");return;}
            for(Word w:books[book])if((old==null||!w.id.equals(old.id))&&w.w.equalsIgnoreCase(word)){toast("当前词库已有该单词。");return;}
            Word revised=Word.edited(old,word,phonetic.getText().toString().trim(),zh,english.getText().toString().trim(),example.getText().toString().trim());
            saveEdit(old,revised);((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(spelling.getWindowToken(),0);wordDetail(revised,q,fav);toast("单词已保存");
        });
        if(old!=null)link(body,"从本词库删除",false,()->new AlertDialog.Builder(this).setTitle("删除 "+old.w+"？").setMessage("只从当前词库删除，不影响其他词库。").setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{deleteWord(old);library(q,fav);}).show());
    }
    Review review(Word w){String s=prefs.getString(key(w),null);if(s==null)return Review.fresh();try{String[] p=s.split(",");return new Review(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),Double.parseDouble(p[3]));}catch(Exception e){return Review.fresh();}}
    boolean seen(Word w){return prefs.contains(key(w));}
    boolean favorite(Word w){return prefs.getBoolean("f:"+key(w),false);}
    void toggleFavorite(Word w){prefs.edit().putBoolean("f:"+key(w),!favorite(w)).apply();}
    void grade(Word w,int q){boolean first=!seen(w);Review r=review(w).grade(q,day());SharedPreferences.Editor ed=prefs.edit().putString(key(w),r.repetitions+","+r.interval+","+r.due+","+r.ease);
        String k=(first?"new:":"rev:")+book+":"+day();ed.putInt(k,prefs.getInt(k,0)+1);ed.apply();}
    int count(String what,int offset){return prefs.getInt(what+":"+book+":"+(day()-offset),0);}
    int goal(){return prefs.getInt("goal",20);}
    int streak(){int n=0;for(int i=0;i<3650;i++){boolean any=false;for(int b=0;b<2;b++)for(String t:new String[]{"new","rev","quiz"})if(prefs.getInt(t+":"+b+":"+(day()-i),0)>0)any=true;if(any)n++;else if(i!=0)break;}return n;}
    int[] metrics(){int[] m=new int[5];for(Word w:books[book]){if(seen(w)){m[0]++;Review r=review(w);if(r.interval>=21&&r.repetitions>=3)m[2]++;if(r.due<=day())m[1]++;}else m[3]++;if(favorite(w))m[4]++;}return m;}
    void chooser(LinearLayout l){LinearLayout r=row();for(int i=0;i<2;i++){final int b=i;weight(r,button(BOOK_NAMES[i]+"  ·  "+books[i].size(),book==i,()->{book=b;prefs.edit().putInt("book",b).apply();navigate(tab);}));}add(l,r);gap(l,14);}
    void home(){busy=false;start(0,true);header("LINGO / DAILY STUDY","今天，记住一点","把记忆交给时间，保持每天的节奏。");chooser(body);
        int[] m=metrics();LinearLayout c=panel(body);add(c,bold("今日学习目标",16,ink));gap(c,12);
        ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);p.setMax(goal());p.setProgress(Math.min(goal(),count("new",0)));p.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));add(c,p);gap(c,9);
        add(c,bold(count("new",0)+" / "+goal()+"  个新词",27,ink));add(c,text("连续学习 "+streak()+" 天 · 今日复习 "+count("rev",0)+" · 练习 "+count("quiz",0),14,muted));
        LinearLayout due=panel(body);add(due,bold("待复习 "+m[1]+" 个",21,ink));add(due,text("按间隔重复计划自动安排",14,muted));gap(due,12);
        link(due,"开始学习新词",true,()->begin("新词"));link(due,"复习到期单词",false,()->begin("复习"));link(due,"练习测试",false,this::quizSetup);
        LinearLayout detail=panel(body);add(detail,text("已学习 "+m[0]+"  ·  已掌握 "+m[2]+"  ·  收藏 "+m[4],15,ink));add(detail,text("词库按 ECDICT 高考/中考标签与 GRE 难度筛选；可编辑。",12,muted));
    }
    void begin(String mode){round=new ArrayList<>();for(Word w:books[book]){if(mode.equals("新词")&&!seen(w)||mode.equals("复习")&&seen(w)&&review(w).due<=day()||mode.equals("收藏")&&favorite(w))round.add(w);}
        if(round.isEmpty()){toast("这一组没有可学习的单词。");return;}if(mode.equals("复习"))Collections.sort(round,(a,b)->Integer.compare(review(a).due,review(b).due));else if(mode.equals("收藏"))Collections.shuffle(round,rng);
        if(round.size()>10)round=new ArrayList<>(round.subList(0,10));
        at=known=missed=stars=0;roundMode=mode;flipped=false;busy=true;renderCard();autoSpeak(round.get(0));
    }
    float x0,y0;
    void renderCard(){if(at>=round.size()){cardDone();return;}busy=true;start(0,false);backLink(this::exitRound);Word w=round.get(at);
        header(BOOK_NAMES[book]+" / "+roundMode,"记忆卡片", (at+1)+" / "+round.size()+"   点击翻面 · 左滑不认识 / 右滑认识 / 上滑收藏");
        LinearLayout card=panel(body);card.setMinimumHeight(dp(290));card.setGravity(Gravity.CENTER);pad(card,18,25,18,25);
        TextView word=bold(w.w,34,ink);word.setGravity(Gravity.CENTER);add(card,word);gap(card,8);
        TextView phon=text(w.ph.isEmpty()?"":"/"+w.ph+"/",17,muted);phon.setGravity(Gravity.CENTER);add(card,phon);gap(card,22);
        if(flipped){TextView cn=text(w.zh,19,ink);cn.setGravity(Gravity.CENTER);add(card,cn);if(!w.en.isEmpty()){gap(card,12);add(card,text(w.en,15,muted));}}else{TextView clue=text("轻触卡片查看释义",16,muted);clue.setGravity(Gravity.CENTER);add(card,clue);}
        card.setOnClickListener(v->{flipped=!flipped;renderCard();});
        card.setOnTouchListener((v,e)->{
            if(e.getAction()==MotionEvent.ACTION_DOWN){x0=e.getX();y0=e.getY();return true;}
            if(e.getAction()==MotionEvent.ACTION_MOVE){float dx=e.getX()-x0,dy=e.getY()-y0;if(Math.abs(dx)>dp(28)||dy<-dp(28)){v.getParent().requestDisallowInterceptTouchEvent(true);v.setTranslationX(dx*.35f);v.setRotation(dx/dp(30));}return true;}
            if(e.getAction()==MotionEvent.ACTION_UP){float dx=e.getX()-x0,dy=e.getY()-y0;v.setRotation(0);v.setTranslationX(0);
                if(Math.abs(dx)>dp(80))rate(dx>0?4:1,false);else if(dy<-dp(70))rate(2,true);else v.performClick();return true;}
            if(e.getAction()==MotionEvent.ACTION_CANCEL){v.setRotation(0);v.setTranslationX(0);return true;}return true;});
        if(flipped){LinearLayout examples=panel(body);examplePanel(examples,w);}
        link(body,"🔊  播放单词发音",false,()->speak(w));
        LinearLayout controls=row();weight(controls,button("✗ 不认识",false,()->rate(1,false)));weight(controls,button("★ 收藏",false,()->rate(2,true)));weight(controls,button("✓ 认识",true,()->rate(4,false)));add(body,controls);gap(body,12);
        add(body,text("每次评分立即保存。认识的词会逐步延长复习间隔。",13,muted));
    }
    void rate(int q,boolean star){if(at>=round.size())return;Word w=round.get(at);if(star){if(!favorite(w))toggleFavorite(w);stars++;}else if(q>=3)known++;else missed++;grade(w,q);at++;flipped=false;renderCard();if(at<round.size())autoSpeak(round.get(at));}
    void exitRound(){new AlertDialog.Builder(this).setTitle("结束本轮？").setMessage("已完成的评分会保留。").setNegativeButton("继续",null).setPositiveButton("返回首页",(d,w)->home()).show();}
    void cardDone(){busy=false;start(0,false);header("SESSION COMPLETE","本轮完成！","认识 "+known+" 个 · 不认识 "+missed+" 个 · 收藏 "+stars+" 个");
        LinearLayout c=panel(body);add(c,bold(Math.round(100.0*known/Math.max(1,round.size()))+"%  认识率",33,accent));add(c,text("进度已保存，下次继续。",15,muted));link(body,"再来一组",true,()->{home();begin(roundMode);});link(body,"返回首页",false,this::home);}
    <T> ArrayAdapter<T> spinnerAdapter(T[] values){return new ArrayAdapter<T>(this,android.R.layout.simple_spinner_dropdown_item,values){
        @Override public View getView(int p,View v,android.view.ViewGroup parent){TextView t=(TextView)super.getView(p,v,parent);t.setTextColor(ink);t.setBackgroundColor(paper);return t;}
        @Override public View getDropDownView(int p,View v,android.view.ViewGroup parent){TextView t=(TextView)super.getDropDownView(p,v,parent);t.setTextColor(ink);t.setBackgroundColor(paper);return t;}
    };}
    void quizSetup(){busy=false;start(0,false);backLink(this::home);header("PRACTICE","练习测试","选择题、拼写、听力，或随机混合。");
        LinearLayout c=panel(body);add(c,bold("题型",17,ink));Spinner modes=new Spinner(this);String[] options={"混合练习","看词选义","看义拼词","听音选词"};modes.setAdapter(spinnerAdapter(options));modes.setSelection(Arrays.asList(options).indexOf(quizMode));add(c,modes);gap(c,12);
        add(c,bold("题量",17,ink));Spinner sizes=new Spinner(this);Integer[] ns={5,10,15,20};sizes.setAdapter(spinnerAdapter(ns));sizes.setSelection(Arrays.asList(ns).indexOf(quizCount));add(c,sizes);
        gap(c,12);add(c,bold("每题时间",17,ink));Spinner secs=new Spinner(this);Integer[] ss={0,10,15,20,30};secs.setAdapter(spinnerAdapter(ss));secs.setSelection(Arrays.asList(ss).indexOf(quizSeconds));add(c,secs);add(c,text("0 = 不限时",12,muted));
        link(body,"开始练习",true,()->{if(books[book].isEmpty()){toast("当前词库为空。");return;}quizMode=(String)modes.getSelectedItem();quizCount=(Integer)sizes.getSelectedItem();quizSeconds=(Integer)secs.getSelectedItem();ArrayList<Word> list=new ArrayList<>();for(Word w:books[book])if(seen(w))list.add(w);if(list.size()<quizCount)list=new ArrayList<>(books[book]);Collections.shuffle(list,rng);beginQuiz(new ArrayList<>(list.subList(0,Math.min(quizCount,list.size()))));});
    }
    void beginQuiz(ArrayList<Word> q){round=q;wrong=new ArrayList<>();at=right=0;quizStarted=SystemClock.elapsedRealtime();busy=true;showQuestion();}
    void showQuestion(){if(at>=round.size()){quizDone();return;}answered=false;int token=++questionToken;busy=true;start(0,false);backLink(this::exitRound);
        Word w=round.get(at);type=quizMode.equals("看词选义")?0:quizMode.equals("看义拼词")?1:quizMode.equals("听音选词")?2:rng.nextInt(3);
        if(type==2&&!speechReady)type=0;
        header("QUIZ / "+BOOK_NAMES[book],new String[]{"看词选义","看义拼词","听音选词"}[type],"第 "+(at+1)+" / "+round.size()+" 题   已答对 "+right);
        timeLabel=bold(quizSeconds==0?"不限时":quizSeconds+" 秒",15,accent);add(body,timeLabel);gap(body,10);
        LinearLayout c=panel(body);TextView prompt=bold(type==0?w.w:type==1?w.zh:"听一听，然后选出单词",type==0?29:20,ink);add(c,prompt);
        if(type==1){EditText input=new EditText(this);input.setSingleLine(true);input.setHint("输入英文单词");input.setTextColor(ink);input.setHintTextColor(muted);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(c,input);
            link(c,"确认答案",true,()->{((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);judge(input.getText().toString().trim().equalsIgnoreCase(w.w),false,token);});}
        else{if(type==2){link(c,"🔊 再听一遍",false,()->speak(w));speak(w);}ArrayList<String> opts=new ArrayList<>();String correct=type==0?w.zh:w.w;opts.add(correct);int tries=0;while(opts.size()<4&&tries++<100){Word other=books[book].get(rng.nextInt(books[book].size()));String choice=type==0?other.zh:other.w;if(!opts.contains(choice))opts.add(choice);}Collections.shuffle(opts,rng);
            for(String o:opts)link(body,o.replace("\n","；"),false,()->judge(o.equals(correct),false,token));}
        if(quizSeconds>0)timer=new CountDownTimer(quizSeconds*1000L,1000){public void onTick(long ms){if(token==questionToken&&!answered)timeLabel.setText((ms+999)/1000+" 秒");}public void onFinish(){judge(false,true,token);}}.start();
    }
    void cancelTimer(){if(timer!=null){timer.cancel();timer=null;}}
    void judge(boolean ok,boolean timed,int token){if(token!=questionToken||answered||!busy)return;answered=true;cancelTimer();Word w=round.get(at);if(ok)right++;else wrong.add(w);String k="quiz:"+book+":"+day();prefs.edit().putInt(k,prefs.getInt(k,0)+1).apply();
        start(0,false);header("ANSWER",ok?"回答正确！":timed?"时间到":"再记一次","第 "+(at+1)+" / "+round.size()+" 题");
        LinearLayout c=panel(body);add(c,bold(w.w,30,ok?accent:bad));add(c,text(w.ph,16,muted));gap(c,12);add(c,text(w.zh,19,ink));if(!w.en.isEmpty())add(c,text(w.en,15,muted));examplePanel(c,w);link(c,"🔊 发音",false,()->speak(w));
        link(body,at+1==round.size()?"查看结果":"下一题",true,()->{at++;showQuestion();});}
    void quizDone(){busy=false;start(0,false);header("RESULT","练习完成",right+" / "+round.size()+" 正确 · "+((SystemClock.elapsedRealtime()-quizStarted)/1000)+" 秒");LinearLayout c=panel(body);add(c,bold(Math.round(100.0*right/Math.max(1,round.size()))+"%",44,accent));
        if(!wrong.isEmpty()){add(c,bold("错题回顾",18,ink));for(Word w:wrong){gap(c,10);add(c,bold(w.w+"  "+w.ph,17,ink));add(c,text(w.zh,14,muted));link(c,"🔊 "+w.w,false,()->speak(w));}link(body,"错题再练",true,()->beginQuiz(new ArrayList<>(wrong)));}
        link(body,"再练一组",wrong.isEmpty(),this::quizSetup);link(body,"返回首页",false,this::home);}
    void library(String query,boolean fav){busy=false;start(1,true);header("VOCABULARY","我的词库","搜索、收藏、编辑和新增自定义单词。");chooser(body);link(body,"＋ 新增单词",true,()->editWord(null,query,fav));LinearLayout filter=row();weight(filter,button("全部词汇",!fav,()->library("",false)));weight(filter,button("我的收藏",fav,()->library("",true)));add(body,filter);gap(body,8);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("搜索英文 / 中文");search.setTextColor(ink);search.setHintTextColor(muted);search.setText(query);add(body,search);gap(body,8);
        LinearLayout results=col();add(body,results);Runnable update=()->fillWords(results,search.getText().toString(),fav,50);update.run();
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){update.run();}public void afterTextChanged(Editable e){}});
        if(fav)link(body,"学习收藏",true,()->begin("收藏"));
    }
    void fillWords(LinearLayout list,String query,boolean fav,int limit){list.removeAllViews();String q=query.trim().toLowerCase(Locale.ROOT);int matched=0;ArrayList<Word> result=new ArrayList<>();
        for(Word w:books[book]){if(fav&&!favorite(w))continue;if(!q.isEmpty()&&!w.w.toLowerCase(Locale.ROOT).contains(q)&&!w.zh.contains(q))continue;matched++;if(result.size()<limit)result.add(w);}
        add(list,text("匹配 "+matched+" 词 · 显示 "+result.size()+" 词",13,muted));gap(list,8);
        for(Word w:result){LinearLayout item=panel(list);LinearLayout r=row();TextView title=bold(w.w,21,ink);r.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView star=button(favorite(w)?"★":"☆",false,()->{toggleFavorite(w);fillWords(list,query,fav,limit);});r.addView(star,new LinearLayout.LayoutParams(dp(55),-2));add(item,r);if(!w.ph.isEmpty())add(item,text(w.ph,13,muted));TextView mini=text(w.zh,15,ink);mini.setMaxLines(3);add(item,mini);item.setOnClickListener(v->wordDetail(w,query,fav));}
        if(matched>limit)link(list,"加载更多",false,()->fillWords(list,query,fav,limit+50));}
    void wordDetail(Word w,String q,boolean fav){busy=false;start(1,false);backLink(()->library(q,fav));header(BOOK_NAMES[book],w.w,w.ph);LinearLayout c=panel(body);add(c,bold("中文释义",15,accent));add(c,text(w.zh,20,ink));if(!w.en.isEmpty()){gap(c,16);add(c,bold("English definition",15,accent));add(c,text(w.en,16,ink));}link(c,"🔊 单词发音",false,()->speak(w));examplePanel(c,w);link(c,favorite(w)?"取消收藏":"★ 收藏",false,()->{toggleFavorite(w);wordDetail(w,q,fav);});link(body,"✎ 编辑单词",true,()->editWord(w,q,fav));}
    void stats(){busy=false;start(2,true);header("YOUR PROGRESS","学习记录","每一次记忆都算数。");chooser(body);int[] m=metrics();LinearLayout c=panel(body);add(c,bold(m[0]+" / "+books[book].size()+"  已学习",23,ink));ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);p.setMax(books[book].size());p.setProgress(m[0]);p.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));add(c,p);gap(c,10);add(c,text("待学习 "+m[3]+"   学习中 "+(m[0]-m[2])+"   已掌握 "+m[2],14,muted));add(c,text("连续 "+streak()+" 天 · 待复习 "+m[1]+" 个",15,ink));
        LinearLayout d=panel(body);add(d,bold("近 7 天学习量",18,ink));int max=1;for(int i=0;i<7;i++)max=Math.max(max,count("new",i)+count("rev",i));for(int i=6;i>=0;i--){int n=count("new",i)+count("rev",i);add(d,text((i==0?"今天":i+" 天前")+"  ·  "+n,13,muted));ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setMax(max);b.setProgress(n);b.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));add(d,b);gap(d,7);}LinearLayout badge=panel(body);add(badge,bold("学习里程碑",18,ink));for(int n:new int[]{1,100,500,1000})add(badge,text((m[0]>=n?"✓":"○")+"  累计学习 "+n+" 词",15,m[0]>=n?accent:muted));}
    void settings(){busy=false;start(3,true);header("PREFERENCES","学习设置","所有学习数据保存在本机。");LinearLayout c=panel(body);TextView goalLabel=bold("每日新词目标："+goal(),18,ink);add(c,goalLabel);SeekBar seek=new SeekBar(this);seek.setMax(18);seek.setProgress((goal()-10)/5);add(c,seek);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){int v=10+p*5;goalLabel.setText("每日新词目标："+v);if(user)prefs.edit().putInt("goal",v).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        Switch auto=new Switch(this);auto.setText("自动播放卡片发音");auto.setTextColor(ink);auto.setChecked(prefs.getBoolean("auto",false));auto.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean("auto",v).apply());add(c,auto);gap(c,14);Switch uk=new Switch(this);uk.setText("英式发音（关闭为美式）");uk.setTextColor(ink);uk.setChecked(prefs.getBoolean("uk",false));uk.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean("uk",v).apply());add(c,uk);
        LinearLayout theme=panel(body);add(theme,bold("外观",18,ink));String[] codes={"system","light","dark"},names={"跟随系统","浅色","深色"};for(int i=0;i<3;i++){final String code=codes[i];link(theme,names[i],prefs.getString("theme","system").equals(code),()->{prefs.edit().putString("theme",code).apply();settings();});}
        LinearLayout info=panel(body);add(info,bold("词库与数据",18,ink));add(info,text("高中英语："+books[0].size()+" 词\nGRE："+books[1].size()+" 词\n词库：ECDICT（MIT）\n例句：Tatoeba / WordNet（来源见例句）\n版本 1.1.0 · Android 6.0+",15,ink));link(info,"查看词库授权",false,()->{try(InputStream in=getAssets().open("ECDICT-LICENSE.txt")){ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1)o.write(b,0,n);new AlertDialog.Builder(this).setTitle("ECDICT / MIT").setMessage(o.toString("UTF-8")).setPositiveButton("关闭",null).show();}catch(Exception e){toast("无法打开授权文件");}});
        link(info,"例句来源与授权",false,()->{
            TextView msg=text("Tatoeba 例句：贡献者姓名和句号见每个例句；CC BY 2.0 FR。\nhttps://creativecommons.org/licenses/by/2.0/fr/\n\nWordNet 3.0：Princeton University，授权全文见下方。",14,ink);
            try(InputStream in=getAssets().open("WORDNET-LICENSE.txt")){ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1)o.write(b,0,n);msg.append("\n\n"+o.toString("UTF-8"));}catch(Exception ignored){}
            ScrollView sc=new ScrollView(this);pad(sc,18,12,18,12);sc.addView(msg);new AlertDialog.Builder(this).setTitle("例句授权").setView(sc).setPositiveButton("关闭",null).show();
        });
        link(info,"重置当前词库的学习进度",false,()->new AlertDialog.Builder(this).setTitle("清除 "+BOOK_NAMES[book]+" 的进度？").setMessage("此操作不可撤销。收藏与单词库会保留。").setNegativeButton("取消",null).setPositiveButton("继续",(di,wi)->new AlertDialog.Builder(this).setTitle("再次确认").setMessage("仅清除当前词库的学习与练习记录。").setNegativeButton("取消",null).setPositiveButton("清除",(dd,ww)->{SharedPreferences.Editor e=prefs.edit();for(String k:prefs.getAll().keySet())if(k.startsWith("p:"+book+":")||k.startsWith("new:"+book+":")||k.startsWith("rev:"+book+":")||k.startsWith("quiz:"+book+":"))e.remove(k);e.apply();toast("进度已清除");settings();}).show()).show());
    }
    @Override public void onBackPressed(){if(busy)exitRound();else if(tab!=0)home();else super.onBackPressed();}
    @Override protected void onDestroy(){cancelTimer();if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}
