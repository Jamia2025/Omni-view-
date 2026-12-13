package com.omniview.lite;
import android.content.Context;
import android.graphics.*;
import android.view.*;

/** A single bitmap, fit-to-screen and gesture zoom. Not a full tiled renderer yet. */
final class ZoomView extends View {
    private Bitmap bitmap;private float zoom=1,x,y,lastX,lastY;private int pointer=-1;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);private final ScaleGestureDetector scale;private final GestureDetector gesture;
    ZoomView(Context c){super(c);setContentDescription("Document page. Pinch to zoom; drag to pan.");
        scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){float old=zoom;zoom=Math.max(1,Math.min(6,zoom*d.getScaleFactor()));float ratio=zoom/old;x=(x+getWidth()/2f-d.getFocusX())*ratio-getWidth()/2f+d.getFocusX();y=(y+getHeight()/2f-d.getFocusY())*ratio-getHeight()/2f+d.getFocusY();clamp();invalidate();return true;}});
        gesture=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){@Override public boolean onDown(MotionEvent e){return true;}@Override public boolean onDoubleTap(MotionEvent e){zoom=zoom>1?1:2;x=y=0;clamp();invalidate();return true;}});
    }
    void setBitmap(Bitmap b){bitmap=b;zoom=1;x=y=0;invalidate();}
    void setPaper(int mode){if(mode==1)paint.setColorFilter(new ColorMatrixColorFilter(new float[]{-1,0,0,0,255,0,-1,0,0,255,0,0,-1,0,255,0,0,0,1,0}));else if(mode==2)paint.setColorFilter(new ColorMatrixColorFilter(new float[]{1,0,0,0,0,0,.94f,0,0,0,0,0,.80f,0,0,0,0,0,1,0}));else paint.setColorFilter(null);invalidate();}
    private float fit(){return bitmap==null?1:Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());}
    private void clamp(){if(bitmap==null)return;float s=fit()*zoom;float mx=Math.max(0,(bitmap.getWidth()*s-getWidth())/2),my=Math.max(0,(bitmap.getHeight()*s-getHeight())/2);x=Math.max(-mx,Math.min(mx,x));y=Math.max(-my,Math.min(my,y));}
    @Override protected void onDraw(Canvas c){super.onDraw(c);c.drawColor(Color.rgb(14,20,24));if(bitmap==null)return;float s=fit()*zoom,w=bitmap.getWidth()*s,h=bitmap.getHeight()*s,l=(getWidth()-w)/2+x,t=(getHeight()-h)/2+y;c.drawBitmap(bitmap,null,new RectF(l,t,l+w,t+h),paint);}
    @Override public boolean onTouchEvent(MotionEvent e){scale.onTouchEvent(e);gesture.onTouchEvent(e);switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:pointer=e.getPointerId(0);lastX=e.getX();lastY=e.getY();break;
        case MotionEvent.ACTION_MOVE:int i=e.findPointerIndex(pointer);if(i>=0){float nx=e.getX(i),ny=e.getY(i);if(!scale.isInProgress()&&e.getPointerCount()==1){x+=nx-lastX;y+=ny-lastY;clamp();invalidate();}lastX=nx;lastY=ny;}break;
        case MotionEvent.ACTION_POINTER_UP:int up=e.getActionIndex();if(e.getPointerId(up)==pointer){int j=up==0?1:0;pointer=e.getPointerId(j);lastX=e.getX(j);lastY=e.getY(j);}break;
        case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:pointer=-1;break;
    }return true;}
}
