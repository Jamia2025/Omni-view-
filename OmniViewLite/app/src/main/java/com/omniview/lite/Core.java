package com.omniview.lite;

import java.io.*;
import java.util.Locale;

/** Pure Java policies, tested without Android. */
final class Core {
    private Core() {}
    enum Kind { PDF, IMAGE, TEXT, UNKNOWN }
    static Kind detect(String name, String mime, byte[] head, int n) {
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        String m = mime == null ? "" : mime.toLowerCase(Locale.ROOT);
        if (n >= 5 && head[0]=='%' && head[1]=='P' && head[2]=='D' && head[3]=='F' && head[4]=='-') return Kind.PDF;
        if (n>=4 && (head[0]&255)==255 && (head[1]&255)==216 && (head[2]&255)==255) return Kind.IMAGE;
        if (n>=8 && (head[0]&255)==137 && head[1]=='P' && head[2]=='N' && head[3]=='G') return Kind.IMAGE;
        if (n>=6 && head[0]=='G' && head[1]=='I' && head[2]=='F') return Kind.IMAGE;
        if (n>=12 && head[0]=='R' && head[1]=='I' && head[2]=='F' && head[3]=='F' && head[8]=='W' && head[9]=='E' && head[10]=='B' && head[11]=='P') return Kind.IMAGE;
        if (n>=2 && head[0]=='B' && head[1]=='M') return Kind.IMAGE;
        if (n>=4 && head[0]=='P' && head[1]=='K' && (head[2]==3 || head[2]==5 || head[2]==7)) return Kind.UNKNOWN;
        if (m.equals("application/pdf") || lower.endsWith(".pdf")) return Kind.PDF;
        if (lower.matches(".*\\.(avif|svg|tif|tiff|psd|raw|dng)$")) return Kind.UNKNOWN;
        if (m.startsWith("image/") || lower.matches(".*\\.(jpg|jpeg|png|gif|webp|bmp|heic|heif|ico)$")) return Kind.IMAGE;
        if (m.startsWith("text/") || lower.matches(".*\\.(txt|md|csv|tsv|log|json|xml|html|htm|yaml|yml|java|kt|py|js|ts|css|c|cpp|h|sql|ini|sh|bat|rst)$")) return Kind.TEXT;
        return Kind.UNKNOWN;
    }
    static int[] fit(int width,int height,int desiredWidth,long maxPixels) {
        if(width<=0||height<=0||desiredWidth<=0||maxPixels<=0) throw new IllegalArgumentException("Invalid dimensions");
        double s=Math.min((double)desiredWidth/width, Math.sqrt((double)maxPixels/((double)width*height)));
        int w=(int)Math.max(1,Math.min(8192,Math.floor(width*s)));
        int h=(int)Math.max(1,Math.min(8192,Math.floor(height*s)));
        if((long)w*h>maxPixels) { if(w>=h) w=(int)Math.max(1,maxPixels/h); else h=(int)Math.max(1,maxPixels/w); }
        return new int[]{w,h};
    }
    interface Cancel { boolean cancelled(); }
    static long copyBounded(InputStream in,OutputStream out,long limit,Cancel cancel) throws IOException {
        byte[] buf=new byte[65536]; long total=0; int n;
        while(true) {
            if(cancel.cancelled()) throw new InterruptedIOException("Cancelled");
            n=in.read(buf); if(n<0) break; if(n==0) continue;
            if(n>limit-total) throw new IOException("Temporary copy exceeds safe storage limit");
            out.write(buf,0,n); total+=n;
        }
        return total;
    }
    static String readChunk(PushbackReader r,int limit) throws IOException {
        char[] buf=new char[limit]; int n=0;
        while(n<limit){ int k=r.read(buf,n,limit-n); if(k<0)break; if(k==0)continue; n+=k; }
        if(n>0 && Character.isHighSurrogate(buf[n-1])) { int c=r.read(); if(c>=0){ if(Character.isLowSurrogate((char)c))return new String(buf,0,n)+(char)c; r.unread(c); } }
        return new String(buf,0,n);
    }
}
