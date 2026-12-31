package fun.mijian.ime;

import android.content.Context;
import android.graphics.Rect;
import android.view.*;
import android.widget.*;
import java.util.*;

final class CandidateBar extends LinearLayout {
    private final LinearLayout line, rows;
    private final HorizontalScrollView strip;
    private final ScrollView page;
    private final TextView toggle;
    private final LinkedHashMap<String,Runnable> actions=new LinkedHashMap<>();
    private final ArrayList<TextView> cells=new ArrayList<>();
    private final Runnable resize;
    private Runnable more;
    private int ink,accent;
    private TextView hover,source;
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }

    CandidateBar(Context c,Runnable resize) {
        super(c);
        this.resize=resize;
        setOrientation(VERTICAL);
        LinearLayout top=new LinearLayout(c);
        addView(top,-1,dp(46));
        strip=new HorizontalScrollView(c);
        line=new LinearLayout(c);
        strip.addView(line);
        top.addView(strip,new LayoutParams(0,-1,1));
        toggle=new TextView(c);
        toggle.setGravity(Gravity.CENTER);
        toggle.setTextSize(21);
        top.addView(toggle,dp(44),-1);
        toggle.setOnClickListener(v->{ if (expanded()) collapse(); else expand(); });
        page=new ScrollView(c);
        rows=new LinearLayout(c);
        rows.setOrientation(VERTICAL);
        page.addView(rows);
        addView(page,-1,dp(getResources().getConfiguration().orientation==2 ? 156 : 208));
        page.setVisibility(GONE);
    }
    boolean expanded() { return page.getVisibility()==VISIBLE; }
    void cancelSlide() {
        highlight(null);
        if (source!=null && source.getParent()!=null) source.getParent().requestDisallowInterceptTouchEvent(false);
        source=null;
    }
    private void highlight(TextView v) {
        if (hover==v) return;
        if (hover!=null) hover.setBackgroundColor(0);
        hover=v;
        if (v!=null) v.setBackgroundColor((accent & 0xffffff)|0x55000000);
    }
    private void collapse() {
        boolean wasExpanded=expanded();
        cancelSlide();
        page.setVisibility(GONE);
        rows.removeAllViews();
        cells.removeIf(v->v.getParent()!=line);
        toggle.setText("⌄");
        toggle.setContentDescription("展开候选");
        if (wasExpanded) resize.run();
    }
    void reset(int text,int color,Runnable load) {
        collapse();
        more=load;
        ink=text;
        accent=color;
        toggle.setTextColor(color);
        toggle.setVisibility(GONE);
        actions.clear();
        cells.clear();
        line.removeAllViews();
        strip.scrollTo(0,0);
    }
    void spelling(TextView v) { line.addView(v,-2,-1); }
    void add(String word,Runnable action) {
        if (actions.putIfAbsent(word,action)!=null) return;
        toggle.setVisibility(VISIBLE);
        line.addView(cell(word,action,actions.size()==1),-2,-1);
    }
    void extra(String word,Runnable action) { actions.putIfAbsent(word,action); }
    private void expand() {
        if (more!=null) { more.run(); more=null; }
        int width=getWidth();
        LinearLayout row=null;
        int used=0;
        for (Map.Entry<String,Runnable> entry:actions.entrySet()) {
            TextView v=cell(entry.getKey(),entry.getValue(),row==null);
            int w=Math.min(width,Math.max(dp(52),(int)Math.ceil(v.getPaint().measureText(entry.getKey()))+dp(26)));
            if (row==null || used+w>width) {
                row=new LinearLayout(getContext());
                rows.addView(row,-1,dp(50));
                used=0;
            }
            row.addView(v,w,-1);
            used+=w;
        }
        page.scrollTo(0,0);
        page.setVisibility(VISIBLE);
        toggle.setText("⌃");
        toggle.setContentDescription("收起候选");
        resize.run();
    }
    private TextView cell(String word,Runnable action,boolean first) {
        TextView v=new TextView(getContext());
        v.setText(word);
        v.setGravity(Gravity.CENTER);
        v.setTextSize(21);
        v.setSingleLine();
        v.setTextColor(first ? accent : ink);
        v.setPadding(dp(12),0,dp(12),0);
        v.setOnClickListener(view->{ if (actions.get(word)==action) action.run(); });
        v.setOnLongClickListener(view->{
            source=v;
            v.getParent().requestDisallowInterceptTouchEvent(true);
            highlight(v);
            return true;
        });
        cells.add(v);
        return v;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int kind=e.getActionMasked();
        if (kind==MotionEvent.ACTION_DOWN) cancelSlide();
        if (source==null) return super.dispatchTouchEvent(e);
        if (kind==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1) {
            cancelSlide();
            return super.dispatchTouchEvent(e);
        }
        Rect bounds=new Rect();
        TextView hit=null;
        int[] xy=new int[2];
        getRootView().getLocationOnScreen(xy);
        for (TextView v:cells) {
            if (v.getGlobalVisibleRect(bounds)) {
                if (bounds.contains((int)e.getRawX()-xy[0],(int)e.getRawY()-xy[1])) { hit=v; break; }
            }
        }
        highlight(hit);
        if (kind==MotionEvent.ACTION_UP) {
            cancelSlide();
            MotionEvent cancel=MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            if (hit!=null) hit.performClick();
        }
        return true;
    }
}
