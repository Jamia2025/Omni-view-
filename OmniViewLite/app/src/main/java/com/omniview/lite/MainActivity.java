package com.omniview.lite;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Activity {
    private static final int PICK=42, BG=0xff111a20, CARD=0xff203039, INK=0xffedf3f2, MUTED=0xffaabcc0, ACCENT=0xff98dcc7;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile int generation; private volatile boolean destroyed;
    private ReaderSession session; // owned exclusively by worker
    private android.content.SharedPreferences prefs;
    private LinearLayout root, tools; private FrameLayout content;
    private TextView status, heading, pageLabel, textView; private ScrollView textScroll;
    private ZoomView zoom; private Button prev,next,sharp,theme,reset,find;
    private Uri activeUri; private String activeName=""; private Core.Kind activeKind;
    private boolean reading,busy,sharpMode; private int page,pageCount,chunk,paper;
    private String lastMetrics="No document measured yet.", deviceMetrics="Device profile pending.";
    private int viewportWidth,viewportHeight;
    private long launchStart;

    @Override public void onCreate(Bundle saved){super.onCreate(saved);launchStart=SystemClock.elapsedRealtime();
        prefs=getSharedPreferences("omniview",MODE_PRIVATE);paper=prefs.getInt("paper",0);
        viewportWidth=getResources().getDisplayMetrics().widthPixels;viewportHeight=getResources().getDisplayMetrics().heightPixels;
        worker.execute(()->{File d=new File(getNoBackupFilesDir(),"spool");File[] fs=d.listFiles();if(fs!=null)for(File f:fs)if(f.isFile()&&System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();});
        showHome();
        root.post(()->{if(destroyed)return;long elapsed=SystemClock.elapsedRealtime()-launchStart; worker.execute(()->{String s=deviceReport()+"\nHome layout ready: "+elapsed+" ms after Activity.onCreate\n"+memoryReport();runOnUiThread(()->deviceMetrics=s);});});
        if(saved!=null&&saved.getString("uri")!=null){Uri u=Uri.parse(saved.getString("uri"));open(u,saved.getInt("page",0));}
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int sp,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);return t;}
    private GradientDrawable bg(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private Button button(String name,Runnable action){Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(INK);b.setBackground(bg(CARD,10));b.setMinHeight(dp(48));b.setMinimumWidth(dp(48));b.setPadding(dp(12),dp(4),dp(12),dp(4));b.setOnClickListener(v->action.run());return b;}
    private void addButton(LinearLayout l,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(48));p.setMargins(0,0,dp(6),0);l.addView(b,p);}
    private void gap(LinearLayout l,int size){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(size)));}
    private void base(){root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);setContentView(root);}
    private void showHome(){
        reading=false;activeUri=null;activeKind=null;busy=false;if(zoom!=null)zoom.setBitmap(null);if(content!=null)content.removeAllViews();zoom=null;textView=null;textScroll=null;content=null;tools=null;heading=null;status=null;pageLabel=null;prev=next=sharp=theme=reset=find=null;
        base(); ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(20),dp(22),dp(20),dp(22));scroll.addView(body);
        TextView brand=label("OMNIVIEW / LITE",13,ACCENT);brand.setLetterSpacing(.13f);brand.setTypeface(null,Typeface.BOLD);body.addView(brand);gap(body,10);
        TextView title=label("Read more.\nUse less.",32,INK);title.setTypeface(null,Typeface.BOLD);body.addView(title);gap(body,8);
        body.addView(label("A native, offline viewer for Android 11.\nExperimental build 0.1 • trusted local files only",14,MUTED));gap(body,20);
        Button open=button("Open a file",this::pick);open.setBackground(bg(ACCENT,14));open.setTextColor(BG);body.addView(open,new LinearLayout.LayoutParams(-1,dp(58)));gap(body,12);
        body.addView(label("PDF  ·  Images  ·  Plain text  ·  Source code",13,MUTED));gap(body,24);
        TextView recent=label("Continue reading",19,INK);recent.setTypeface(null,Typeface.BOLD);body.addView(recent);gap(body,8);
        JSONArray arr=recents();int n=Math.min(10,arr.length());
        if(n==0){body.addView(label("Your opened files will appear here.",14,MUTED));}
        for(int i=0;i<n;i++){JSONObject j=arr.optJSONObject(i);if(j==null)continue;String u=j.optString("uri"),name=j.optString("name","Document");int p=j.optInt("page");
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(bg(CARD,12));row.setPadding(dp(12),dp(6),dp(6),dp(6));
            TextView item=label(name+(p>0?"\nPage "+(p+1):""),14,INK);item.setMaxLines(3);row.addView(item,new LinearLayout.LayoutParams(0,dp(56),1));item.setGravity(Gravity.CENTER_VERTICAL);item.setOnClickListener(v->open(Uri.parse(u),p));
            Button remove=button("×",()->{removeRecent(u);showHome();});remove.setContentDescription("Remove from recent files");row.addView(remove,new LinearLayout.LayoutParams(dp(48),dp(48)));body.addView(row,new LinearLayout.LayoutParams(-1,-2));gap(body,6);
        }
        gap(body,20);Button diag=button("Device diagnostics & test report",this::diagnostics);body.addView(diag,new LinearLayout.LayoutParams(-1,dp(48)));gap(body,10);
        body.addView(label("Visual PDF baseline: no PDF text selection, encrypted PDF support, continuous scrolling or Office rendering yet. Images are sampled to the screen; text is loaded in bounded sections.",13,MUTED));gap(body,10);
        body.addView(label("No internet permission, advertising or background service.",13,ACCENT));
    }
    private void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){message("No system file picker available.");}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=PICK||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri u=data.getData();pruneGrants(u);try{if((data.getFlags()&Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)!=0)getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}open(u,0);
    }
    private void open(Uri uri,int startPage){
        if(destroyed)return;int token=++generation;reading=true;activeUri=uri;activeName="Opening file";activeKind=null;page=0;pageCount=0;chunk=0;sharpMode=false;busy=true;showReader();status.setText("Detecting format…");long start=SystemClock.elapsedRealtime();
        worker.execute(()->{closeWorker();if(stale(token))return;ReaderSession candidate=null;try{
            String name=fileName(uri),mime=getContentResolver().getType(uri);byte[] head=new byte[64];int count=0;
            try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot access document");int k;while(count<head.length&&(k=in.read(head,count,head.length-count))>0)count+=k;}
            Core.Kind kind=Core.detect(name,mime,head,count);if(kind==Core.Kind.UNKNOWN)throw new IOException("This format is not supported in the baseline build.");
            candidate=new ReaderSession(getApplicationContext(),uri,kind,()->stale(token));candidate.open();session=candidate;candidate=null;
            int countPages=session.pageCount;int initial=Math.max(0,Math.min(startPage,countPages-1));Bitmap bitmap=null;String text=null;
            if(kind==Core.Kind.PDF)bitmap=session.page(initial,viewportWidth,false);else if(kind==Core.Kind.IMAGE)bitmap=session.image(viewportWidth,viewportHeight);else text=session.nextText();
            if(stale(token)){if(bitmap!=null)bitmap.recycle();closeWorker();return;}
            final Bitmap b=bitmap;final String s=text;final int ci=session.chunkIndex; final boolean empty=session.textEnd;
            runOnUiThread(()->{if(stale(token)){if(b!=null)b.recycle();return;}activeName=name;activeKind=kind;pageCount=countPages;page=initial;chunk=ci;heading.setText(name);showPayload(b,s);busy=false;updateTools(empty);remember(uri,name,page);recordWhenDrawn(token,start,"Open "+kind);});
        }catch(Exception e){if(candidate!=null)candidate.close();closeWorker();fail(token,e);}});
    }
    private void showReader(){base();LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(8),dp(4),dp(8),dp(4));addButton(top,button("‹ Home",this::leave));heading=label(activeName,16,INK);heading.setMaxLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));addButton(top,button("Info",this::diagnostics));root.addView(top);
        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        pageLabel=label("",13,ACCENT);pageLabel.setGravity(Gravity.CENTER);root.addView(pageLabel,new LinearLayout.LayoutParams(-1,dp(24)));
        HorizontalScrollView bar=new HorizontalScrollView(this);bar.setHorizontalScrollBarEnabled(false);tools=new LinearLayout(this);tools.setPadding(dp(8),dp(4),dp(8),dp(4));bar.addView(tools);root.addView(bar);
        prev=button("Previous",()->renderPage(page-1));next=button("Next",()->{if(activeKind==Core.Kind.TEXT)loadText(false);else renderPage(page+1);});sharp=button("Sharper",()->{sharpMode=!sharpMode;renderPage(page);});theme=button("Paper",this::cyclePaper);reset=button("Start",()->loadText(true));find=button("Go to",this::jump);
        for(Button b:new Button[]{prev,next,find,sharp,reset,theme})addButton(tools,b);
        status=label("",12,MUTED);status.setPadding(dp(10),dp(4),dp(10),dp(8));root.addView(status);updateTools(false);
    }
    private void showPayload(Bitmap b,String text){content.removeAllViews();zoom=null;textView=null;textScroll=null;
        if(b!=null){zoom=new ZoomView(this);zoom.setBitmap(b);content.addView(zoom,new FrameLayout.LayoutParams(-1,-1));if(activeKind==Core.Kind.PDF)zoom.setPaper(paper);}
        else {textScroll=new ScrollView(this);textView=label(text==null?"":text,17,INK);textView.setPadding(dp(18),dp(18),dp(18),dp(18));textView.setLineSpacing(dp(4),1f);textView.setTextIsSelectable(true);textScroll.addView(textView,new ScrollView.LayoutParams(-1,-2));content.addView(textScroll,new FrameLayout.LayoutParams(-1,-1));applyPaper();}
    }
    private void updateTools(boolean end){boolean pdf=activeKind==Core.Kind.PDF,txt=activeKind==Core.Kind.TEXT;
        prev.setVisibility(pdf?View.VISIBLE:View.GONE);next.setVisibility(pdf||txt?View.VISIBLE:View.GONE);find.setVisibility(pdf?View.VISIBLE:View.GONE);sharp.setVisibility(pdf?View.VISIBLE:View.GONE);reset.setVisibility(txt?View.VISIBLE:View.GONE);theme.setVisibility(pdf||txt?View.VISIBLE:View.GONE);
        prev.setEnabled(!busy&&page>0);next.setEnabled(!busy&&((pdf&&page+1<pageCount)||(txt&&!end)));find.setEnabled(!busy);sharp.setEnabled(!busy);reset.setEnabled(!busy);theme.setEnabled(!busy);
        sharp.setText(sharpMode?"Standard":"Sharper");next.setText(txt?"Next section":"Next");pageLabel.setText(pdf?"Page "+(page+1)+" / "+pageCount:txt?"Text section "+Math.max(1,chunk):activeKind==Core.Kind.IMAGE?"Image preview":"");
    }
    private void renderPage(int target){if(busy||activeKind!=Core.Kind.PDF||target<0||target>=pageCount)return;busy=true;updateTools(false);status.setText("Rendering…");int token=generation;long start=SystemClock.elapsedRealtime();boolean useSharp=sharpMode;
        worker.execute(()->{if(stale(token)||session==null)return;try{Bitmap b=session.page(target,viewportWidth,useSharp);runOnUiThread(()->{if(stale(token)){b.recycle();return;}page=target;zoom.setBitmap(b);zoom.setPaper(paper);busy=false;updateTools(false);remember(activeUri,activeName,page);recordWhenDrawn(token,start,"Render PDF page");});}catch(Exception e){fail(token,e);}});
    }
    private void loadText(boolean restart){if(busy||activeKind!=Core.Kind.TEXT)return;busy=true;updateTools(false);status.setText("Reading next section…");int token=generation;long start=SystemClock.elapsedRealtime();worker.execute(()->{if(stale(token)||session==null)return;try{if(restart)session.resetText();String text=session.nextText();boolean end=session.textEnd;int c=session.chunkIndex;runOnUiThread(()->{if(stale(token))return;if(!end||restart){chunk=c;textView.setText(text);textScroll.scrollTo(0,0);}busy=false;updateTools(end);recordWhenDrawn(token,start,end?"End of text":"Read text section");});}catch(Exception e){fail(token,e);}});}
    private void jump(){EditText e=new EditText(this);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setHint("1–"+pageCount);new AlertDialog.Builder(this).setTitle("Go to page").setView(e).setPositiveButton("Go",(d,w)->{try{int p=Integer.parseInt(e.getText().toString());if(p<1||p>pageCount)throw new NumberFormatException();renderPage(p-1);}catch(NumberFormatException ex){message("Enter a page from 1 to "+pageCount);}}).setNegativeButton("Cancel",null).show();}
    private void cyclePaper(){paper=(paper+1)%3;prefs.edit().putInt("paper",paper).apply();applyPaper();}
    private void applyPaper(){if(zoom!=null&&activeKind==Core.Kind.PDF)zoom.setPaper(paper);if(textView!=null){int back=paper==1?0xff202124:paper==2?0xffefe3c6:Color.WHITE;int fg=paper==1?0xffdedede:paper==2?0xff4d4130:0xff202020;textView.setBackgroundColor(back);textScroll.setBackgroundColor(back);textView.setTextColor(fg);}}
    private boolean stale(int token){return destroyed||generation!=token;}
    private void closeWorker(){if(session!=null){session.close();session=null;}}
    private void leave(){++generation;worker.execute(this::closeWorker);showHome();pruneGrants(null);}
    private void fail(int token,Exception e){String msg=e instanceof SecurityException?"Cannot open this file. It may be encrypted or access may have expired.":e.getMessage();if(msg==null||msg.isEmpty())msg="Unable to display this document.";final String detail=msg;runOnUiThread(()->{if(stale(token))return;leave();message(detail);});}
    private void message(String s){if(!destroyed)new AlertDialog.Builder(this).setTitle("OmniView Lite").setMessage(s).setPositiveButton("OK",null).show();}
    private String fileName(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String s=c.getString(0);if(s!=null&&!s.isEmpty())return s;}}catch(RuntimeException ignored){}return "Document";}
    private JSONArray recents(){try{return new JSONArray(prefs.getString("recent","[]"));}catch(JSONException e){return new JSONArray();}}
    private void pruneGrants(Uri keep){
        HashSet<String> recent=new HashSet<>();JSONArray a=recents();for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null)recent.add(j.optString("uri"));}
        for(UriPermission p:getContentResolver().getPersistedUriPermissions())if(p.isReadPermission()&&!p.getUri().equals(keep)&&!recent.contains(p.getUri().toString()))release(p.getUri().toString());
    }
    private boolean hasGrant(String u){for(UriPermission p:getContentResolver().getPersistedUriPermissions())if(p.isReadPermission()&&p.getUri().toString().equals(u))return true;return false;}
    private void release(String u){try{getContentResolver().releasePersistableUriPermission(Uri.parse(u),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}}
    private void removeRecent(String u){JSONArray arr=recents(),newArr=new JSONArray();for(int i=0;i<arr.length();i++){JSONObject j=arr.optJSONObject(i);if(j!=null&&!j.optString("uri").equals(u))newArr.put(j);}prefs.edit().putString("recent",newArr.toString()).apply();release(u);}
    private void remember(Uri u,String name,int p){if(u==null||!hasGrant(u.toString()))return;JSONArray a=recents(),b=new JSONArray();try{JSONObject j=new JSONObject();j.put("uri",u.toString());j.put("name",name);j.put("page",p);b.put(j);}catch(JSONException ignored){}for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j==null||j.optString("uri").equals(u.toString()))continue;if(b.length()<20)b.put(j);else release(j.optString("uri"));}prefs.edit().putString("recent",b.toString()).apply();}
    private void recordWhenDrawn(int token,long start,String action){content.post(()->{if(stale(token))return;long time=SystemClock.elapsedRealtime()-start;status.setText(action+" · "+time+" ms (UI ready)");worker.execute(()->{String report=action+"\nUI ready latency: "+time+" ms\n"+memoryReport();runOnUiThread(()->{if(!stale(token))lastMetrics=report;});});});}
    private String memoryReport(){Debug.MemoryInfo m=new Debug.MemoryInfo();Debug.getMemoryInfo(m);Runtime r=Runtime.getRuntime();return "Process PSS: "+m.getTotalPss()/1024.0+" MiB\nJava used: "+(r.totalMemory()-r.freeMemory())/(1048576.0)+" MiB\nNative allocated heap: "+Debug.getNativeHeapAllocatedSize()/1048576.0+" MiB";}
    private String deviceReport(){ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();am.getMemoryInfo(mi);String ext="unknown";try{ext=String.valueOf(android.os.ext.SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R));}catch(RuntimeException ignored){}
        String web="unknown";try{android.content.pm.PackageInfo pi=android.webkit.WebView.getCurrentWebViewPackage();if(pi!=null)web=pi.packageName+" "+pi.versionName;}catch(RuntimeException ignored){}
        return "OmniView Lite 0.1 baseline\nDevice: "+Build.MANUFACTURER+" "+Build.MODEL+"\nAndroid: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\nSecurity patch: "+Build.VERSION.SECURITY_PATCH+"\nABIs: "+Arrays.toString(Build.SUPPORTED_ABIS)+"\nHeap class: "+am.getMemoryClass()+" MiB\nLow RAM flag: "+am.isLowRamDevice()+"\nTotal RAM: "+mi.totalMem/1048576+" MiB\nAvailable system RAM: "+mi.availMem/1048576+" MiB\nFree internal storage: "+new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes()/1048576+" MiB\nDisplay: "+viewportWidth+" × "+viewportHeight+"\nR SDK extension: "+ext+"\nSystem WebView: "+web;
    }
    private void diagnostics(){if(destroyed)return;String report=deviceMetrics+"\n\nLatest operation\n"+lastMetrics+"\n\nNote: local debug sample, not peak memory or a full benchmark.";TextView t=label(report,13,INK);t.setTextIsSelectable(true);t.setPadding(dp(18),dp(10),dp(18),dp(10));ScrollView sv=new ScrollView(this);sv.addView(t);new AlertDialog.Builder(this).setTitle("Device & performance report").setView(sv).setPositiveButton("Copy",(d,w)->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("OmniView diagnostics",report));Toast.makeText(this,"Report copied",Toast.LENGTH_SHORT).show();}).setNeutralButton("Share",(d,w)->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,report);startActivity(Intent.createChooser(i,"Share diagnostics"));}).setNegativeButton("Close",null).show();}
    @Override public void onBackPressed(){if(reading)leave();else super.onBackPressed();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(reading&&activeUri!=null){out.putString("uri",activeUri.toString());out.putInt("page",page);}}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_RUNNING_CRITICAL&&level!=TRIM_MEMORY_UI_HIDDEN&&reading&&!busy){if(activeUri!=null)remember(activeUri,activeName,page);leave();}}
    @Override protected void onDestroy(){destroyed=true;++generation;if(zoom!=null)zoom.setBitmap(null);worker.execute(this::closeWorker);worker.shutdown();super.onDestroy();}
}
