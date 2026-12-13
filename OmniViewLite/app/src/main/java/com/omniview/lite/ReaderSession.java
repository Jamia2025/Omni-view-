package com.omniview.lite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.os.StatFs;
import android.system.Os;
import android.system.OsConstants;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Worker-owned session. All methods, including close(), are called on one serial worker. */
final class ReaderSession implements AutoCloseable {
    final Context context; final Uri uri; final Core.Kind kind; final Core.Cancel cancel;
    private PdfRenderer pdf; private File scratch; private PushbackReader text;
    int pageCount, chunkIndex; boolean textEnd;
    ReaderSession(Context c, Uri u, Core.Kind k, Core.Cancel token){ context=c;uri=u;kind=k;cancel=token; }
    private InputStream input() throws IOException {
        InputStream in=context.getContentResolver().openInputStream(uri);
        if(in==null)throw new IOException("File provider returned no stream"); return in;
    }
    private void check() throws InterruptedIOException {if(cancel.cancelled())throw new InterruptedIOException("Cancelled");}
    void open() throws Exception {
        check();
        if(kind==Core.Kind.PDF){
            ParcelFileDescriptor fd=context.getContentResolver().openFileDescriptor(uri,"r");
            if(fd==null)throw new IOException("Cannot open file descriptor");
            boolean seekable=true;
            try { Os.lseek(fd.getFileDescriptor(),0,OsConstants.SEEK_CUR); } catch(android.system.ErrnoException e){seekable=false;}
            if(!seekable){
                fd.close();
                File dir=new File(context.getNoBackupFilesDir(),"spool");
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create scratch folder");
                long free=new StatFs(dir.getAbsolutePath()).getAvailableBytes();
                long limit=Math.min(128L<<20,Math.min(free/10,free-(512L<<20)));
                if(limit<=0)throw new IOException("Insufficient free storage for non-seekable PDF");
                scratch=File.createTempFile("pdf-",".tmp",dir);
                try(InputStream in=input(); OutputStream out=new FileOutputStream(scratch)){Core.copyBounded(in,out,limit,cancel);}
                fd=ParcelFileDescriptor.open(scratch,ParcelFileDescriptor.MODE_READ_ONLY);
            }
            try{check();pdf=new PdfRenderer(fd);}
            catch(Exception e){try{fd.close();}catch(IOException ignored){} throw e;}
            pageCount=pdf.getPageCount(); if(pageCount<1)throw new IOException("PDF has no pages");
        }else if(kind==Core.Kind.TEXT){resetText();}
    }
    Bitmap page(int index,int width,boolean sharp) throws IOException {
        check();
        if(pdf==null)throw new IOException("No open PDF");
        try(PdfRenderer.Page p=pdf.openPage(index)){
            int[] dims=Core.fit(p.getWidth(),p.getHeight(),Math.min(sharp?width*2:width,1800),sharp?2_500_000L:1_500_000L);
            Bitmap b=Bitmap.createBitmap(dims[0],dims[1],Bitmap.Config.ARGB_8888);
            try { b.eraseColor(Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);check();return b; }
            catch(RuntimeException|IOException e){b.recycle();throw e;}
        }
    }
    Bitmap image(int width,int height) throws IOException {
        check();
        ImageDecoder.Source src=ImageDecoder.createSource(context.getContentResolver(),uri);
        Bitmap b=ImageDecoder.decodeBitmap(src,(decoder,info,source)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            if(w<=0||h<=0||(long)w*h>250_000_000L)throw new IllegalArgumentException("Image dimensions exceed baseline safety limit");
            double scale=Math.min(1.0,Math.min((double)width/w,(double)height/h));
            int desired=Math.max(1,(int)Math.floor(w*scale));
            int[] dims=Core.fit(w,h,desired,1_500_000L);
            decoder.setTargetSize(dims[0],dims[1]);decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        if(cancel.cancelled()){b.recycle();check();}return b;
    }
    void resetText() throws IOException {
        if(text!=null){text.close();text=null;}
        PushbackInputStream in=new PushbackInputStream(new BufferedInputStream(input(),16384),3);
        try{
            byte[] bom=new byte[3];int n=0,k;while(n<3&&(k=in.read(bom,n,3-n))>0)n+=k;
            int offset=0; java.nio.charset.Charset cs=StandardCharsets.UTF_8;
            if(n>=3&&(bom[0]&255)==239&&(bom[1]&255)==187&&(bom[2]&255)==191)offset=3;
            else if(n>=2&&(bom[0]&255)==255&&(bom[1]&255)==254){cs=StandardCharsets.UTF_16LE;offset=2;}
            else if(n>=2&&(bom[0]&255)==254&&(bom[1]&255)==255){cs=StandardCharsets.UTF_16BE;offset=2;}
            if(n>offset)in.unread(bom,offset,n-offset);
            text=new PushbackReader(new BufferedReader(new InputStreamReader(in,cs),16384),1);chunkIndex=0;textEnd=false;
        }catch(IOException|RuntimeException e){in.close();throw e;}
    }
    String nextText() throws IOException {check();String s=Core.readChunk(text,16384);check();if(s.isEmpty())textEnd=true;else chunkIndex++;return s;}
    @Override public void close(){
        if(pdf!=null){try{pdf.close();}catch(RuntimeException ignored){}pdf=null;}
        if(text!=null){try{text.close();}catch(IOException ignored){}text=null;}
        if(scratch!=null){scratch.delete();scratch=null;}
    }
}
