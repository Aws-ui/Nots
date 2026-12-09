package com.awstudio.notes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.text.DateFormat;
import java.util.*;

public class MainActivity extends Activity {
    static class Note {
        String id = UUID.randomUUID().toString(), title = "", body = "";
        long updated = System.currentTimeMillis();
        boolean pinned = false;
        int color = 0;
        JSONObject json() throws JSONException {
            return new JSONObject().put("id",id).put("title",title).put("body",body)
                .put("updated",updated).put("pinned",pinned).put("color",color);
        }
    }
    final ArrayList<Note> notes = new ArrayList<>();
    final int[] lightCards = {0xffFFFFFF,0xffFFF0CA,0xffE6F6E9,0xffE6ECFF,0xffFFE7F0};
    final int[] darkCards = {0xff25233A,0xff493D27,0xff243D32,0xff293653,0xff492D40};
    final String[] colorNames = {"Default", "Amber", "Mint", "Blue", "Rose"};
    SharedPreferences prefs;
    boolean dark, pinnedOnly, editing;
    int bg, fg, muted, panel, accent;
    String query = "";
    LinearLayout root, list;
    TextView count, pinFilter;
    Note current;
    EditText titleInput, bodyInput;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("aw_notes_v1", MODE_PRIVATE);
        dark = prefs.getBoolean("dark", false);
        try {
            JSONArray saved = new JSONArray(prefs.getString("notes", "[]"));
            for (int i=0;i<saved.length();i++) {
                JSONObject j=saved.getJSONObject(i); Note n=new Note();
                n.id=j.optString("id",n.id); n.title=j.optString("title"); n.body=j.optString("body");
                n.updated=j.optLong("updated",n.updated); n.pinned=j.optBoolean("pinned");
                n.color=Math.max(0,Math.min(4,j.optInt("color"))); notes.add(n);
            }
        } catch (JSONException e) { Toast.makeText(this,"Could not read saved notes",Toast.LENGTH_LONG).show(); }
        if(state!=null && state.getString("editingId")!=null) {
            for(Note n:notes) if(n.id.equals(state.getString("editingId"))) { openEditor(n); return; }
        }
        showHome();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        if(editing && current!=null) { saveDraft(); out.putString("editingId",current.id); }
        super.onSaveInstanceState(out);
    }
    @Override protected void onPause() { if(editing) saveDraft(); super.onPause(); }
    @Override public void onBackPressed() { if(editing) { saveDraft(); showHome(); } else super.onBackPressed(); }
    void persist() {
        try {
            JSONArray a=new JSONArray(); for(Note n:notes) a.put(n.json());
            if(!prefs.edit().putString("notes",a.toString()).commit()) Toast.makeText(this,"Storage write failed",Toast.LENGTH_LONG).show();
        } catch(JSONException e) { Toast.makeText(this,"Could not save notes",Toast.LENGTH_LONG).show(); }
    }
    int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    void palette() {
        bg=dark?0xff171623:0xffF6F4FB; fg=dark?0xffF8F6FF:0xff222037;
        muted=dark?0xffBEB9D4:0xff6D6880; panel=dark?0xff25233A:Color.WHITE;
        accent=dark?0xffB5A1FF:0xff6545CF;
        getWindow().setStatusBarColor(bg); getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (android.os.Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
    }
    GradientDrawable rounded(int color, float radius) { GradientDrawable d=new GradientDrawable(); d.setColor(color);d.setCornerRadius(dp(radius));return d; }
    LinearLayout vertical() { LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l; }
    LinearLayout horizontal() { LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l; }
    TextView label(String s,int size,int col,boolean bold) { TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(col);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t; }
    TextView action(String s, int color, Runnable r) { TextView t=label(s,14,color,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(14),dp(12),dp(14),dp(12));t.setMinHeight(dp(48));t.setOnClickListener(v->r.run());return t; }
    void margin(LinearLayout parent,View child,int width,int height,int top) { LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width,height);p.topMargin=dp(top);parent.addView(child,p); }
    void startScreen() {
        palette();root=vertical();root.setBackgroundColor(bg);root.setPadding(dp(20),dp(16),dp(20),dp(12));
        if(android.os.Build.VERSION.SDK_INT>=35) applyModernInsets();
        setContentView(root);root.requestApplyInsets();
    }
    @android.annotation.TargetApi(35)
    void applyModernInsets() {
        root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(dp(20)+bars.left,dp(16)+bars.top,dp(20)+bars.right,dp(12)+Math.max(bars.bottom,ime.bottom));
            return WindowInsets.CONSUMED;
        });
    }
    void showHome() {
        editing=false; current=null; titleInput=null;bodyInput=null;startScreen();
        LinearLayout header=horizontal();TextView brand=label("AW / NOTES",12,accent,true);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView theme=action(dark?"Light mode":"Dark mode",accent,()->{dark=!dark;prefs.edit().putBoolean("dark",dark).apply();showHome();});header.addView(theme);root.addView(header);
        margin(root,label("Your thoughts.",32,fg,true),-1,-2,4);
        margin(root,label("A little space for everything.",15,muted,false),-1,-2,4);
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(16);search.setTextColor(fg);search.setHintTextColor(muted);search.setHint("Search notes…");search.setPadding(dp(16),dp(12),dp(16),dp(12));search.setBackground(rounded(panel,16));search.setText(query);margin(root,search,-1,dp(54),22);
        LinearLayout filters=horizontal();count=label("",14,muted,true);filters.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        pinFilter=action(pinnedOnly?"Show all":"Pinned only",accent,()->{pinnedOnly=!pinnedOnly;pinFilter.setText(pinnedOnly?"Show all":"Pinned only");renderList();});filters.addView(pinFilter);margin(root,filters,-1,-2,10);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);list=vertical();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView add=action("＋  New note",Color.WHITE,()->openEditor(new Note()));add.setTextSize(17);add.setBackground(rounded(0xff6545CF,20));margin(root,add,-1,dp(58),12);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){query=s.toString();renderList();}public void afterTextChanged(Editable e){}});
        root.setFocusableInTouchMode(true);root.requestFocus();renderList();
    }
    String noteTitle(Note n) { return n.title.trim().isEmpty()?"Untitled note":n.title; }
    void renderList() {
        list.removeAllViews();ArrayList<Note> visible=new ArrayList<>();String q=query.trim().toLowerCase(Locale.ROOT);
        for(Note n:notes) if((!pinnedOnly||n.pinned)&&(n.title+"\n"+n.body).toLowerCase(Locale.ROOT).contains(q)) visible.add(n);
        Collections.sort(visible,(a,b)->a.pinned!=b.pinned?(a.pinned?-1:1):Long.compare(b.updated,a.updated));count.setText(visible.size()+ (visible.size()==1?" note":" notes"));
        if(visible.isEmpty()) { TextView empty=label(notes.isEmpty()?"No notes yet.\nTap New note to get started.":"No matching notes.",16,muted,false);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(45),0,dp(45));list.addView(empty);return; }
        for(Note n:visible) {
            LinearLayout card=vertical();card.setPadding(dp(17),dp(14),dp(17),dp(14));card.setBackground(rounded((dark?darkCards:lightCards)[n.color],18));
            LinearLayout line=horizontal();TextView name=label(noteTitle(n),19,fg,true);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);line.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            if(n.pinned)line.addView(label("  PIN",11,accent,true));card.addView(line);
            if(!n.body.trim().isEmpty()){TextView preview=label(n.body,15,muted,false);preview.setMaxLines(3);preview.setEllipsize(android.text.TextUtils.TruncateAt.END);margin(card,preview,-1,-2,7);}
            LinearLayout footer=horizontal();TextView date=label(DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(n.updated)),11,muted,false);footer.addView(date,new LinearLayout.LayoutParams(0,-2,1));footer.addView(action("⋯",accent,()->noteMenu(n)));card.addView(footer);
            card.setOnClickListener(v->openEditor(n));card.setOnLongClickListener(v->{noteMenu(n);return true;});margin(list,card,-1,-2,10);
        }
    }
    void openEditor(Note n) {
        editing=true;current=n;startScreen();
        LinearLayout bar=horizontal();bar.addView(action("‹  Notes",accent,()->{saveDraft();hideKeyboard();showHome();}));
        View space=new View(this);bar.addView(space,new LinearLayout.LayoutParams(0,1,1));
        bar.addView(action("Save",accent,()->{saveDraft();hideKeyboard();showHome();}));root.addView(bar);
        margin(root,label("WRITE / CAPTURE",12,accent,true),-1,-2,15);
        titleInput=new EditText(this);titleInput.setText(n.title);titleInput.setHint("Note title");titleInput.setTextColor(fg);titleInput.setHintTextColor(muted);titleInput.setTextSize(28);titleInput.setTypeface(Typeface.DEFAULT,Typeface.BOLD);titleInput.setBackgroundColor(Color.TRANSPARENT);titleInput.setPadding(dp(4),dp(12),dp(4),dp(12));titleInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);root.addView(titleInput,new LinearLayout.LayoutParams(-1,-2));
        bodyInput=new EditText(this);bodyInput.setText(n.body);bodyInput.setHint("Start writing here…");bodyInput.setTextColor(fg);bodyInput.setHintTextColor(muted);bodyInput.setTextSize(17);bodyInput.setGravity(Gravity.TOP|Gravity.START);bodyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);bodyInput.setBackground(rounded((dark?darkCards:lightCards)[n.color],20));bodyInput.setPadding(dp(18),dp(18),dp(18),dp(18));root.addView(bodyInput,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout tools=horizontal();TextView pin=action(n.pinned?"Unpin":"Pin",accent,()->{n.pinned=!n.pinned;saveDraft();((TextView)tools.getChildAt(0)).setText(n.pinned?"Unpin":"Pin");});tools.addView(pin,new LinearLayout.LayoutParams(0,-2,1));
        tools.addView(action("Color",accent,()->chooseColor(n,true)),new LinearLayout.LayoutParams(0,-2,1));
        tools.addView(action("Share",accent,()->{saveDraft();share(n);}),new LinearLayout.LayoutParams(0,-2,1));
        tools.addView(action("Delete",dark?0xffffb2b7:0xffB3263A,()->delete(n)),new LinearLayout.LayoutParams(0,-2,1));margin(root,tools,-1,-2,8);
        TextView status=label("Saved on this device when you leave or tap Save.",12,muted,false);margin(root,status,-1,-2,4);
        root.setFocusableInTouchMode(true);root.requestFocus();
    }
    void saveDraft() {
        if(current==null||titleInput==null||bodyInput==null)return;
        String t=titleInput.getText().toString(),b=bodyInput.getText().toString();
        boolean exists=notes.contains(current);
        if(!exists && t.trim().isEmpty() && b.trim().isEmpty())return;
        if(!t.equals(current.title)||!b.equals(current.body)||!exists)current.updated=System.currentTimeMillis();
        current.title=t;current.body=b;if(!exists)notes.add(current);persist();
    }
    void hideKeyboard() { View v=getCurrentFocus();if(v!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(),0); }
    void chooseColor(Note n,boolean inEditor) {
        new AlertDialog.Builder(this).setTitle("Note color").setSingleChoiceItems(colorNames,n.color,(d,i)->{n.color=i;if(inEditor){bodyInput.setBackground(rounded((dark?darkCards:lightCards)[i],20));saveDraft();}else{persist();renderList();}d.dismiss();}).setNegativeButton("Cancel",null).show();
    }
    void noteMenu(Note n) {
        String[] opts={n.pinned?"Unpin":"Pin","Change color","Share","Delete"};
        new AlertDialog.Builder(this).setTitle(noteTitle(n)).setItems(opts,(d,i)->{if(i==0){n.pinned=!n.pinned;persist();renderList();}else if(i==1)chooseColor(n,false);else if(i==2)share(n);else delete(n);}).show();
    }
    void share(Note n) { Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,(n.title.isEmpty()?"":n.title+"\n\n")+n.body);startActivity(Intent.createChooser(i,"Share note")); }
    void delete(Note n) { new AlertDialog.Builder(this).setTitle("Delete note?").setMessage("This note will be permanently removed from this device.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{notes.remove(n);persist();if(editing){editing=false;hideKeyboard();showHome();}else renderList();}).show(); }
}
