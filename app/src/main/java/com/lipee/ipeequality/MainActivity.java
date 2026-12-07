package com.lipee.ipeequality;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;
import java.util.Collections;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.graphics.drawable.GradientDrawable;

public class MainActivity extends Activity {
    private final int PICK_IMAGE=10, PICK_VIDEO=11, CREATE_IMAGE=12, CREATE_VIDEO_NOTE=13;
    private Uri selectedImage, selectedVideo;
    private Bitmap previewBitmap;
    private LinearLayout root, content;
    private TextView status;
    private SeekBar sharpness, brightness;
    private TextView sharpValue, brightValue;
    private int activeTab=0;
    private String videoPreset="Full HD • 60 FPS";
    private int fps=60;
    private boolean motionBlur=false;
    private Transformer activeTransformer;
    private File exportedVideo;
    private ProgressDialog exportDialog;
    private int requestedHeight=1080;
    private int requestedFps=60;


    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(9,9,9));
        getWindow().setNavigationBarColor(Color.rgb(9,9,9));
        showHome();
    }

    private int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density); }
    private GradientDrawable bg(int color, int radius, int stroke){
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke); return d;
    }
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(null,1); return t;
    }
    private LinearLayout column(){ LinearLayout l=new LinearLayout(this); l.setOrientation(1); return l; }
    private LinearLayout row(){ LinearLayout l=new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void pad(View v,int a){v.setPadding(dp(a),dp(a),dp(a),dp(a));}
    private void addSpace(LinearLayout l,int h){ View v=new View(this); l.addView(v,new LinearLayout.LayoutParams(1,dp(h))); }
    private TextView button(String label, boolean primary, Runnable action){
        TextView b=text(label,14,primary?Color.BLACK:Color.WHITE,true); b.setGravity(Gravity.CENTER);
        b.setBackground(bg(primary?Color.WHITE:0xff202020,16,primary?0:0xff383838));
        b.setPadding(dp(16),dp(15),dp(16),dp(15)); b.setOnClickListener(v->action.run()); return b;
    }
    private void base(String title, String subtitle){
        root=column(); root.setBackgroundColor(0xff090909);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        content=column(); content.setPadding(dp(20),dp(20),dp(20),dp(24));
        scroll.addView(content); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout header=row();
        TextView mark=text("◉",28,Color.WHITE,true); header.addView(mark);
        LinearLayout names=column(); names.setPadding(dp(10),0,0,0);
        names.addView(text("iPee Quality",20,Color.WHITE,true));
        names.addView(text("IMAGE & VIDEO ENHANCER",9,0xff929292,true));
        header.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(text("2026",11,0xffaaaaaa,true));
        content.addView(header); addSpace(content,28);
        content.addView(text(title,28,Color.WHITE,true)); addSpace(content,5);
        content.addView(text(subtitle,13,0xffa0a0a0,false)); addSpace(content,22);
        status=text("Pronto para começar",12,0xffa8a8a8,false);
        LinearLayout nav=row(); nav.setPadding(dp(10),dp(10),dp(10),dp(10)); nav.setBackgroundColor(0xff111111);
        String[] tabs={"⌂  Início","▧  Fotos","▶  Vídeos"};
        for(int i=0;i<tabs.length;i++){ final int n=i; TextView t=text(tabs[i],12,activeTab==i?Color.WHITE:0xff777777,true); t.setGravity(Gravity.CENTER); t.setOnClickListener(v->{activeTab=n;if(n==0)showHome();else if(n==1)showPhotos();else showVideos();}); nav.addView(t,new LinearLayout.LayoutParams(0,dp(42),1)); }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
    }
    private void card(LinearLayout parent,String title,String desc,String icon,Runnable click){
        LinearLayout c=column(); c.setPadding(dp(17),dp(17),dp(17),dp(17)); c.setBackground(bg(0xff171717,18,0xff292929));
        TextView ic=text(icon,25,Color.WHITE,true); c.addView(ic); addSpace(c,12);
        c.addView(text(title,17,Color.WHITE,true)); addSpace(c,5);
        c.addView(text(desc,12,0xffaaaaaa,false));
        c.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(12); parent.addView(c,p);
    }
    private void showHome(){
        activeTab=0; base("Melhore sua qualidade.","Ferramentas simples para aprimorar fotos e preparar vídeos.");
        card(content,"Aprimorar fotografia","Nitidez, brilho e redução visual de ruído","▧",()->showPhotos());
        card(content,"Vídeos para jogos","Full HD, escolha de FPS e configuração de motion blur","▶",()->showVideos());
        card(content,"Salvar no Google Drive","Exporte seus arquivos diretamente pelo seletor de destino do Android","☁",()->driveInfo());
        addSpace(content,10);
        content.addView(text("PRIVACIDADE",10,0xff888888,true)); addSpace(content,6);
        content.addView(text("O app não usa banco de dados. Os arquivos permanecem no aparelho até você exportá-los para o Google Drive.",12,0xffaaaaaa,false));
        addSpace(content,20);
        TextView copyright=text("Copyright © Lipee iPee Quality 2026",10,0xff666666,false); copyright.setGravity(Gravity.CENTER); content.addView(copyright);
    }
    private void showPhotos(){
        activeTab=1; base("Aprimorar foto","Selecione uma imagem e ajuste o resultado.");
        TextView preview=text("▧\n\nNenhuma imagem selecionada",16,0xff888888,true); preview.setGravity(Gravity.CENTER);
        preview.setBackground(bg(0xff171717,18,0xff303030)); content.addView(preview,new LinearLayout.LayoutParams(-1,dp(210)));
        addSpace(content,16);
        content.addView(button("Selecionar fotografia",true,()->pick(PICK_IMAGE,"image/*")));
        addSpace(content,18);
        content.addView(text("NITIDEZ",11,0xffaaaaaa,true)); sharpValue=text("35%",12,Color.WHITE,false);
        content.addView(sharpValue); sharpness=new SeekBar(this); sharpness.setMax(100); sharpness.setProgress(35); content.addView(sharpness);
        sharpness.setOnSeekBarChangeListener(listener(sharpValue));
        addSpace(content,10); content.addView(text("BRILHO",11,0xffaaaaaa,true)); brightValue=text("0%",12,Color.WHITE,false); content.addView(brightValue);
        brightness=new SeekBar(this); brightness.setMax(100); brightness.setProgress(50); content.addView(brightness);
        brightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){brightValue.setText((p-50)+"%");}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        addSpace(content,18);
        content.addView(button("Aplicar e exportar para Drive",true,()->{
            if(previewBitmap==null){toast("Selecione uma foto primeiro.");return;}
            Bitmap result=enhance(previewBitmap,sharpness.getProgress(),brightness.getProgress()-50);
            try{File f=new File(getCacheDir(),"ipee_quality_export.jpg");FileOutputStream out=new FileOutputStream(f);result.compress(Bitmap.CompressFormat.JPEG,95,out);out.close(); pendingBitmap=result; createImage();}
            catch(Exception e){toast("Não foi possível preparar a imagem.");}
        }));
        if(selectedImage!=null) loadPreview(preview);
    }
    private Bitmap pendingBitmap;
    private SeekBar.OnSeekBarChangeListener listener(TextView label){
        return new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){label.setText(p+"%");}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}};
    }
    private void showVideos(){
        activeTab=2; base("Vídeos para jogos","Exporte uma cópia processada do vídeo selecionado.");
        TextView selected=text(selectedVideo==null?"Nenhum vídeo selecionado":getName(selectedVideo),13,0xffdddddd,false);
        selected.setPadding(dp(14),dp(14),dp(14),dp(14)); selected.setBackground(bg(0xff171717,14,0xff303030)); content.addView(selected);
        addSpace(content,12); content.addView(button("Selecionar vídeo",true,()->pick(PICK_VIDEO,"video/*")));
        addSpace(content,20); content.addView(text("RESOLUÇÃO DE SAÍDA",11,0xffaaaaaa,true)); addSpace(content,8);
        Spinner resolution=new Spinner(this); String[] resolutions={"Full HD • 1080p","HD • 720p","Manter resolução original"};
        resolution.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,resolutions)); content.addView(resolution);
        addSpace(content,18); content.addView(text("LIMITE DE FPS NA EXPORTAÇÃO",11,0xffaaaaaa,true)); addSpace(content,8);
        Spinner frame=new Spinner(this); String[] rates={"30 FPS","60 FPS","120 FPS"}; frame.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,rates)); frame.setSelection(1); content.addView(frame);
        addSpace(content,18);
        CheckBox blur=new CheckBox(this); blur.setText("Motion Blur (em desenvolvimento)"); blur.setEnabled(false);
        blur.setTextColor(0xff888888); content.addView(blur);
        addSpace(content,12);
        content.addView(text("A exportação converte o vídeo para MP4 e pode redimensionar para 1080p/720p. O FPS selecionado funciona como limite máximo: se o original tiver menos quadros, o app não inventa quadros novos. Interpolação real e Motion Blur serão adicionados numa etapa posterior.",11,0xff999999,false));
        addSpace(content,20);
        content.addView(button("Processar vídeo e salvar no Drive",true,()->{
            if(selectedVideo==null){toast("Selecione um vídeo primeiro.");return;}
            int pos=resolution.getSelectedItemPosition();
            requestedHeight=pos==0?1080:(pos==1?720:0);
            requestedFps=frame.getSelectedItemPosition()==0?30:(frame.getSelectedItemPosition()==1?60:120);
            startVideoExport();
        }));
    }

    private void startVideoExport(){
        try {
            File dir=new File(getCacheDir(),"exports");
            if(!dir.exists())dir.mkdirs();
            exportedVideo=new File(dir,"iPee_Quality_"+System.currentTimeMillis()+".mp4");
            MediaItem mediaItem=MediaItem.fromUri(selectedVideo);
            java.util.List<androidx.media3.common.Effect> videoEffects =
                requestedHeight>0 ? Collections.<androidx.media3.common.Effect>singletonList(
                    Presentation.createForHeight(requestedHeight)) :
                    Collections.<androidx.media3.common.Effect>emptyList();
            EditedMediaItem edited=new EditedMediaItem.Builder(mediaItem)
                .setFrameRate(requestedFps)
                .setEffects(new Effects(Collections.emptyList(),videoEffects))
                .build();

            exportDialog=new ProgressDialog(this);
            exportDialog.setTitle("Processando vídeo");
            exportDialog.setMessage("Preparando exportação…");
            exportDialog.setIndeterminate(true);
            exportDialog.setCancelable(false);
            exportDialog.show();

            activeTransformer=new Transformer.Builder(this)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(new Transformer.Listener(){
                    @Override public void onCompleted(Composition composition, ExportResult result){
                        if(exportDialog!=null)exportDialog.dismiss();
                        saveExportedVideoToDrive();
                    }
                    @Override public void onError(Composition composition, ExportResult result, ExportException exception){
                        if(exportDialog!=null)exportDialog.dismiss();
                        toast("Falha na exportação: "+exception.getMessage());
                    }
                }).build();
            activeTransformer.start(edited,exportedVideo.getAbsolutePath());
        } catch(Exception e){
            if(exportDialog!=null)exportDialog.dismiss();
            toast("Não foi possível iniciar o processamento: "+e.getMessage());
        }
    }

    private void saveExportedVideoToDrive(){
        try {
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("video/mp4");
            i.putExtra(Intent.EXTRA_TITLE,exportedVideo.getName());
            startActivityForResult(i,CREATE_VIDEO_NOTE);
        } catch(Exception e){toast("Vídeo processado, mas não foi possível abrir o seletor de destino.");}
    }

    private String pendingText="";
    private void pick(int code,String type){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(type);startActivityForResult(i,code);}
    private void createImage(){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/jpeg");i.putExtra(Intent.EXTRA_TITLE,"iPee_Quality_"+System.currentTimeMillis()+".jpg");startActivityForResult(i,CREATE_IMAGE);}
    private void loadPreview(TextView preview){
        try{InputStream in=getContentResolver().openInputStream(selectedImage); Bitmap b=BitmapFactory.decodeStream(in);in.close();previewBitmap=b;
            preview.setText(""); preview.setBackgroundColor(0xff171717); preview.setCompoundDrawables(null,null,null,null);
            ImageView image=new ImageView(this); image.setImageBitmap(b); image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int idx=content.indexOfChild(preview); content.removeView(preview); content.addView(image,idx,new LinearLayout.LayoutParams(-1,dp(210)));
        }catch(Exception e){toast("Não foi possível abrir a imagem.");}
    }
    private Bitmap enhance(Bitmap src,int sharp,int bright){
        int w=src.getWidth(),h=src.getHeight();
        Bitmap adjusted=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(adjusted);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float b=bright/100f;
        ColorMatrix cm=new ColorMatrix(new float[]{
            1,0,0,0,b*255, 0,1,0,0,b*255, 0,0,1,0,b*255, 0,0,0,1,0
        });
        paint.setColorFilter(new ColorMatrixColorFilter(cm));
        canvas.drawBitmap(src,0,0,paint);
        paint.setColorFilter(null);
        if(sharp<=0 || w<3 || h<3) return adjusted;

        // Unsharp-style 3x3 convolution blended by the user's sharpness setting.
        int[] input=new int[w*h];
        int[] output=new int[w*h];
        adjusted.getPixels(input,0,w,0,0,w,h);
        float amount=Math.min(1f, sharp/100f);
        for(int y=1;y<h-1;y++){
            for(int x=1;x<w-1;x++){
                int i=y*w+x;
                int center=input[i];
                int[] sums=new int[3];
                for(int c=0;c<3;c++){
                    int cv=(center>>(16-8*c))&255;
                    int up=(input[i-w]>>(16-8*c))&255;
                    int down=(input[i+w]>>(16-8*c))&255;
                    int left=(input[i-1]>>(16-8*c))&255;
                    int right=(input[i+1]>>(16-8*c))&255;
                    int sharpened=5*cv-up-down-left-right;
                    sums[c]=Math.max(0,Math.min(255,Math.round(cv+(sharpened-cv)*amount)));
                }
                output[i]=(center&0xff000000)|(sums[0]<<16)|(sums[1]<<8)|sums[2];
            }
        }
        // Keep the outermost pixels unchanged.
        for(int x=0;x<w;x++){output[x]=input[x];output[(h-1)*w+x]=input[(h-1)*w+x];}
        for(int y=0;y<h;y++){output[y*w]=input[y*w];output[y*w+w-1]=input[y*w+w-1];}
        adjusted.setPixels(output,0,w,0,0,w,h);
        return adjusted;
    }
    private void driveInfo(){
        new AlertDialog.Builder(this).setTitle("Google Drive")
            .setMessage("O Android abrirá o seletor de arquivos do sistema. Se o Google Drive estiver conectado ao aparelho, escolha Drive como destino. Não é usado banco de dados nem servidor próprio.")
            .setPositiveButton("Entendi",null).show();
    }
    private String getName(Uri uri){
        Cursor c=getContentResolver().query(uri,null,null,null,null);
        if(c!=null){try{if(c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}finally{c.close();}}
        return uri.getLastPathSegment();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data); if(res!=RESULT_OK||data==null||data.getData()==null)return;
        Uri u=data.getData();
        try{
            if(req==PICK_IMAGE){selectedImage=u;showPhotos();}
            else if(req==PICK_VIDEO){selectedVideo=u;showVideos();}
            else if(req==CREATE_IMAGE && pendingBitmap!=null){
                OutputStream out=getContentResolver().openOutputStream(u); pendingBitmap.compress(Bitmap.CompressFormat.JPEG,95,out);out.close();toast("Imagem exportada. Escolha Google Drive no seletor para armazenar na nuvem.");pendingBitmap=null;
            } else if(req==CREATE_VIDEO_NOTE){
                if(exportedVideo!=null && exportedVideo.exists()){
                    InputStream in=new FileInputStream(exportedVideo);
                    OutputStream out=getContentResolver().openOutputStream(u);
                    byte[] buffer=new byte[1024*1024]; int n;
                    while((n=in.read(buffer))>0)out.write(buffer,0,n);
                    in.close();out.close();
                    toast("Vídeo processado e salvo no destino escolhido.");
                    exportedVideo.delete(); exportedVideo=null;
                } else {
                    OutputStream out=getContentResolver().openOutputStream(u);out.write(pendingText.getBytes("UTF-8"));out.close();toast("Perfil salvo no destino escolhido.");
                }
            }
        }catch(Exception e){toast("Falha ao salvar o arquivo.");}
    }
}
