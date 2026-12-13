package com.omniview.lite;
import java.io.*;
public class CoreTest {
 public static void main(String[] args)throws Exception {
  assert Core.detect("fake.txt", "text/plain", "%PDF-1.7".getBytes(),8)==Core.Kind.PDF;
  assert Core.detect("book.docx", "text/plain",new byte[]{80,75,3,4},4)==Core.Kind.UNKNOWN;
  assert Core.detect("a.avif","image/avif",new byte[0],0)==Core.Kind.UNKNOWN;
  assert Core.detect("a.txt",null,new byte[0],0)==Core.Kind.TEXT;
  assert Core.detect("a.bin",null,new byte[0],0)==Core.Kind.UNKNOWN;
  for(int w:new int[]{1,720,48000,Integer.MAX_VALUE}) for(int h:new int[]{1,1600,48000,Integer.MAX_VALUE}) {
    int[] d=Core.fit(w,h,1080,2_000_000); assert d[0]>0&&d[1]>0&&(long)d[0]*d[1]<=2_000_000;
  }
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  assert Core.copyBounded(new ByteArrayInputStream(new byte[10]),out,10,()->false)==10;
  try { Core.copyBounded(new ByteArrayInputStream(new byte[11]),out,10,()->false); throw new AssertionError(); } catch(IOException expected){}
  try { Core.copyBounded(new ByteArrayInputStream(new byte[1]),out,10,()->true); throw new AssertionError(); } catch(InterruptedIOException expected){}
  PushbackReader r=new PushbackReader(new StringReader("ab\uD83D\uDE00cd"),1);
  assert Core.readChunk(r,3).equals("ab\uD83D\uDE00"); assert Core.readChunk(r,3).equals("cd"); assert Core.readChunk(r,3).isEmpty();
  System.out.println("Core tests passed: file signatures, dimensions, storage caps, cancellation, text boundaries.");
 }
}
