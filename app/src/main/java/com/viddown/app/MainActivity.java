package com.viddown.app;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.*;
import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.*;
import java.io.*;
public class MainActivity extends Activity {
    EditText input; TextView status; Button btn; Spinner quality; boolean ready=false;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER); l.setPadding(50,50,50,50);
        TextView t=new TextView(this); t.setText("Vid Down"); t.setTextSize(32); t.setGravity(Gravity.CENTER);
        input=new EditText(this); input.setHint("الصق رابط فيس بوك أو يوتيوب");
        btn=new Button(this); btn.setText("تنزيل الفيديو"); btn.setEnabled(false);
        status=new TextView(this); status.setText("جاري التجهيز أول مرة..."); status.setGravity(Gravity.CENTER);
        quality=new Spinner(this); quality.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"1080","720","480","360"}));l.addView(quality); l.addView(input); l.addView(btn); l.addView(status);
        setContentView(l);
        if(getIntent()!=null && Intent.ACTION_SEND.equals(getIntent().getAction()))
            input.setText(getIntent().getStringExtra(Intent.EXTRA_TEXT));
        new Thread(()->{
            try{
        YoutubeDL.getInstance().init(this);try{YoutubeDL.getInstance().updateYoutubeDL(this,YoutubeDL.UpdateChannel._STABLE);}catch(Exception e2){}
                FFmpeg.getInstance().init(this);        
                ready=true;
                runOnUiThread(()->{status.setText("جاهز"); btn.setEnabled(true);});
            }catch(Exception e){ runOnUiThread(()->status.setText("خطأ تجهيز: "+e.getMessage())); }
        }).start();
        btn.setOnClickListener(v->download());
    }
    void download(){
        String q=quality.getSelectedItem().toString();String url=input.getText().toString().trim();
        if(!ready||url.isEmpty()){status.setText("الصق الرابط الأول"); return;}
        btn.setEnabled(false); status.setText("جاري التنزيل 0%");
        new Thread(()->{
            try{
                File dir=getExternalFilesDir(Environment.DIRECTORY_MOVIES);
                String name="video_"+System.currentTimeMillis();
                YoutubeDLRequest r=new YoutubeDLRequest(url);
                r.addOption("--no-playlist");
                r.addOption("-f","bv*[height<="+q+"]+ba/b[height<="+q+" ]/b");
                r.addOption("--merge-output-format","mp4");
                r.addOption("-o",new File(dir,name+".%(ext)s").getAbsolutePath());
                YoutubeDL.getInstance().execute(r,"dl",(p,eta,line)->{
                    runOnUiThread(()->status.setText("جاري التنزيل "+p.intValue()+"%") );return kotlin.Unit.INSTANCE;});
                File[] fs=dir.listFiles((d,n)->n.startsWith(name));
                if(fs==null||fs.length==0) throw new Exception("الملف منزلش");
                saveToGallery(fs[0]);
                runOnUiThread(()->{status.setText("خلص، هتلاقيه في المعرض في Movies/VidDown"); btn.setEnabled(true);});
            }catch(Exception e){
                runOnUiThread(()->{status.setText("فشل: "+e.getMessage()); btn.setEnabled(true);});
            }
        }).start();
    }
    void saveToGallery(File f) throws Exception{
        if(Build.VERSION.SDK_INT<29) return;
        ContentValues cv=new ContentValues();
        cv.put(MediaStore.Video.Media.DISPLAY_NAME,f.getName());
        cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
        cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/VidDown");
        Uri uri=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);
        try(InputStream in=new FileInputStream(f); OutputStream out=getContentResolver().openOutputStream(uri)){
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))>0) out.write(buf,0,n);
        }
    }
}
