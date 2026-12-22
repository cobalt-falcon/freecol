package net.sf.freecol.client.gui;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Timer;
/** Ctrl-left or Ctrl-right drag grabs the main map; ordinary right click opens its menu. */
public final class MainMapPan extends MouseAdapter {
 private static final java.util.logging.Logger logger=java.util.logging.Logger.getLogger(MainMapPan.class.getName());
 private static final int DRAG_THRESHOLD=3;
 // A nominal 16 ms Swing timer produced ~31 ms updates on the measured laptop.
 // Poll sooner, coalescing all movement to the newest position. Unchanged positions
 // never paint; turn processing does not depend on this display-only timer.
 private static final int FRAME_POLL_MILLIS=8;
 public interface Host {
  boolean isAvailable(); boolean accepts(Point point);
  default boolean isReservedGesture(MouseEvent event){return false;}
  void begin(); void move(int dx,int dy); void end();
  default void click(Point point){} // Compatibility; panning never dispatches clicks.
 }
 private final Host host;private final Timer timer;
 private Point pressed,applied,latest;
 private boolean active,captured,canceled,swallowClick;
 private int gestureButton;
 private int frames,events;private long totalPaintNanos,maxPaintNanos,maxEventDelay;
 public MainMapPan(Host host){this.host=host;timer=new Timer(FRAME_POLL_MILLIS,e->flush());timer.setCoalesce(true);}
 @Override public void mousePressed(MouseEvent e){
  if(e.getButton()!=MouseEvent.BUTTON1&&e.getButton()!=MouseEvent.BUTTON3)return;
  cancel();captured=swallowClick=false;
  if(!e.isControlDown()||e.isConsumed()||host.isReservedGesture(e)||!host.isAvailable()||!host.accepts(e.getPoint()))return;
  gestureButton=e.getButton();captured=true;canceled=false;pressed=applied=latest=e.getPoint();e.consume();
  frames=events=0;totalPaintNanos=maxPaintNanos=maxEventDelay=0;
 }
 private void startDragIfNeeded(){
  if(!active&&!canceled&&pressed.distanceSq(latest)>=DRAG_THRESHOLD*DRAG_THRESHOLD){active=true;host.begin();flush();timer.start();}
 }
 @Override public void mouseDragged(MouseEvent e){
  if(!captured)return;e.consume();if(canceled)return;
  events++;maxEventDelay=Math.max(maxEventDelay,Math.max(0,System.currentTimeMillis()-e.getWhen()));
  int mask=gestureButton==MouseEvent.BUTTON3?MouseEvent.BUTTON3_DOWN_MASK:MouseEvent.BUTTON1_DOWN_MASK;
  if(!e.isControlDown()||(e.getModifiersEx()&mask)==0||!host.isAvailable()){cancel();return;}
  latest=e.getPoint();startDragIfNeeded();
 }
 public void flush(){
  if(!active)return;if(!host.isAvailable()){cancel();return;}
  int dx=latest.x-applied.x,dy=latest.y-applied.y;applied=new Point(latest);
  if(dx!=0||dy!=0){long start=System.nanoTime();host.move(dx,dy);long elapsed=System.nanoTime()-start;frames++;totalPaintNanos+=elapsed;maxPaintNanos=Math.max(maxPaintNanos,elapsed);}
 }
 @Override public void mouseReleased(MouseEvent e){
  if(e.getButton()!=gestureButton||!captured)return;e.consume();
  if(!canceled&&e.isControlDown()&&host.isAvailable()){latest=e.getPoint();startDragIfNeeded();flush();}
  cancel();captured=false;swallowClick=true;
 }
 @Override public void mouseClicked(MouseEvent e){
  if(e.getButton()==gestureButton&&swallowClick){e.consume();swallowClick=false;}
 }
 public void cancel(){timer.stop();canceled=true;if(active){active=false;host.end();
  if(frames>0)logger.info(String.format(java.util.Locale.ROOT,
   "Map drag: events=%d frames=%d paint_mean_ms=%.2f paint_max_ms=%.2f input_queue_max_ms=%d",
   events,frames,totalPaintNanos/1e6/frames,maxPaintNanos/1e6,maxEventDelay));
 }}
 public boolean isActive(){return active;}
}
