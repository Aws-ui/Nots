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
        String id = UUID.randomUUID().toString(), title = "", body = "", category = "General";
        long updated = System.currentTimeMillis();
        boolean pinned = false;
        int color = 0;
        JSONObject json() throws JSONException {
            return new JSONObject().put("id",id).put("title",title).put("body",body)
                .put("updated",updated).put("pinned",pinned).put("color",color).put("category",category);
        }
    }
    final ArrayList<Note> notes = new ArrayList<>();
    final int[] lightCards = {0xffFFFFFF,0xffFFF0CA,0xffE6F6E9,0xffE6ECFF,0xffFFE7F0};
    final int[] darkCards = {0xff25233A,0xff493D27,0xff243D32,0xff293653,0xff492D40};
    final String[] colorNames = {"Default", "Amber", "Mint", "Blue", "Rose"};
    SharedPreferences prefs;
    boolean dark, pinnedOnly, editing;
    int bg, fg, muted, panel, accent;
    String query = "", categoryFilter = "";
    static final int BACKUP = 101, RESTORE = 102, PDF = 103;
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
                n.color=Math.max(0,Math.min(4,j.optInt("color"))); n.category=j.optString("category","General"); notes.add(n);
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
        TextView theme=action(dark?"Light mode":"Dark mode",accent,()->{dark=!dark;prefs.edit().putBoolean("dark",dark).apply();showHome();});header.addView(theme);header.addView(action("Backup",accent,()->backupMenu()));root.addView(header);
        margin(root,label("Your thoughts.",32,fg,true),-1,-2,4);
        margin(root,label("A little space for everything.",15,muted,false),-1,-2,4);
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(16);search.setTextColor(fg);search.setHintTextColor(muted);search.setHint("Search notes…");search.setPadding(dp(16),dp(12),dp(16),dp(12));search.setBackground(rounded(panel,16));search.setText(query);margin(root,search,-1,dp(54),22);
        LinearLayout filters=horizontal();count=label("",14,muted,true);filters.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        pinFilter=action(pinnedOnly?"Show all":"Pinned only",accent,()->{pinnedOnly=!pinnedOnly;pinFilter.setText(pinnedOnly?"Show all":"Pinned only");renderList();});filters.addView(pinFilter);margin(root,filters,-1,-2,10);
        TextView cat=action(categoryFilter.isEmpty()?"All categories":categoryFilter,accent,()->filterCategories());cat.setBackground(rounded(panel,12));margin(root,cat,-1,-2,0);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);list=vertical();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView add=action("＋  New note",Color.WHITE,()->openEditor(new Note()));add.setTextSize(17);add.setBackground(rounded(0xff6545CF,20));margin(root,add,-1,dp(58),12);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){query=s.toString();renderList();}public void afterTextChanged(Editable e){}});
        root.setFocusableInTouchMode(true);root.requestFocus();renderList();
    }
    String noteTitle(Note n) { return n.title.trim().isEmpty()?"Untitled note":n.title; }
    void renderList() {
        list.removeAllViews();ArrayList<Note> visible=new ArrayList<>();String q=query.trim().toLowerCase(Locale.ROOT);
        for(Note n:notes) if((!pinnedOnly||n.pinned)&&(categoryFilter.isEmpty()||categoryFilter.equals(n.category))&&(n.title+"\n"+n.body+"\n"+n.category).toLowerCase(Locale.ROOT).contains(q)) visible.add(n);
        Collections.sort(visible,(a,b)->a.pinned!=b.pinned?(a.pinned?-1:1):Long.compare(b.updated,a.updated));count.setText(visible.size()+ (visible.size()==1?" note":" notes"));
        if(visible.isEmpty()) { TextView empty=label(notes.isEmpty()?"No notes yet.\nTap New note to get started.":"No matching notes.",16,muted,false);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(45),0,dp(45));list.addView(empty);return; }
        for(Note n:visible) {
            LinearLayout card=vertical();card.setPadding(dp(17),dp(14),dp(17),dp(14));card.setBackground(rounded((dark?darkCards:lightCards)[n.color],18));
            LinearLayout line=horizontal();TextView name=label(noteTitle(n),19,fg,true);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);line.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            if(n.pinned)line.addView(label("  PIN",11,accent,true));card.addView(line);margin(card,label(n.category,12,accent,true),-1,-2,4);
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
        LinearLayout options=horizontal();TextView cat=action(n.category,accent,()->chooseCategory(n));options.addView(cat,new LinearLayout.LayoutParams(0,-2,1));options.addView(action("Checklist",accent,()->checklist()));options.addView(action("PDF",accent,()->{saveDraft();exportPdf(n);}));margin(root,options,-1,-2,4);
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
        String[] opts={n.pinned?"Unpin":"Pin","Change color","Share","Export PDF","Delete"};
        new AlertDialog.Builder(this).setTitle(noteTitle(n)).setItems(opts,(d,i)->{if(i==0){n.pinned=!n.pinned;persist();renderList();}else if(i==1)chooseColor(n,false);else if(i==2)share(n);else if(i==3)exportPdf(n);else delete(n);}).show();
    }

    void filterCategories() {
        TreeSet<String> unique=new TreeSet<>();
        unique.add("General"); for(Note n:notes)unique.add(n.category);
        ArrayList<String> names=new ArrayList<>();names.add("All categories");names.addAll(unique);
        new AlertDialog.Builder(this).setTitle("Filter categories").setItems(names.toArray(new String[0]),(d,i)->{categoryFilter=i==0?"":names.get(i);showHome();}).show();
    }
    void chooseCategory(Note n) {
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint("Work, Personal, Shopping…");e.setText(n.category);
        new AlertDialog.Builder(this).setTitle("Note category").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            saveDraft();String s=e.getText().toString().trim();n.category=s.isEmpty()?"General":s;saveDraft();openEditor(n);
        }).show();
    }
    void checklist() {
        String[] lines=bodyInput.getText().toString().split("\n",-1);
        ArrayList<String> items=new ArrayList<>();ArrayList<Boolean> states=new ArrayList<>();ArrayList<Integer> positions=new ArrayList<>();
        for(int i=0;i<lines.length;i++){String line=lines[i];if(line.startsWith("[ ] ")||line.startsWith("[x] ")){items.add(line.substring(4));states.add(line.startsWith("[x] "));positions.add(i);}}
        if(items.isEmpty()){addTask();return;}
        boolean[] checked=new boolean[states.size()];for(int i=0;i<checked.length;i++)checked[i]=states.get(i);
        new AlertDialog.Builder(this).setTitle("Checklist").setMultiChoiceItems(items.toArray(new String[0]),checked,(d,i,on)->checked[i]=on)
          .setNegativeButton("Cancel",null).setNeutralButton("Add task",(d,w)->{applyChecklist(lines,items,positions,checked);addTask();})
          .setPositiveButton("Save",(d,w)->applyChecklist(lines,items,positions,checked)).show();
    }
    void applyChecklist(String[] lines,ArrayList<String> items,ArrayList<Integer> positions,boolean[] checked){
        for(int i=0;i<checked.length;i++)lines[positions.get(i)]=(checked[i]?"[x] ":"[ ] ")+items.get(i);
        bodyInput.setText(android.text.TextUtils.join("\n",lines));saveDraft();
    }
    void addTask(){
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint("Task");
        new AlertDialog.Builder(this).setTitle("Add checklist task").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Add",(d,w)->{
            String s=e.getText().toString().trim();if(!s.isEmpty()){if(bodyInput.length()>0)bodyInput.append("\n");bodyInput.append("[ ] "+s);saveDraft();}
        }).show();
    }
    void backupMenu(){
        new AlertDialog.Builder(this).setTitle("Backup & restore").setItems(new String[]{"Export all notes (JSON)","Restore / merge backup"},(d,i)->{
            if(i==0){try{JSONArray a=new JSONArray();for(Note n:notes)a.put(n.json());writePending(a.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));createDoc(BACKUP,"application/json","AW-Notes-backup.json");}catch(Exception ex){notifyError(ex);}}
            else {Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT);in.addCategory(Intent.CATEGORY_OPENABLE);in.setType("*/*");startActivityForResult(in,RESTORE);}
        }).show();
    }
    java.io.File pendingFile(){return new java.io.File(getCacheDir(),"pending-export");}
    void writePending(byte[] bytes)throws java.io.IOException {try(java.io.OutputStream out=new java.io.FileOutputStream(pendingFile())){out.write(bytes);}}
    void createDoc(int code,String type,String filename){Intent in=new Intent(Intent.ACTION_CREATE_DOCUMENT);in.addCategory(Intent.CATEGORY_OPENABLE);in.setType(type);in.putExtra(Intent.EXTRA_TITLE,filename);startActivityForResult(in,code);}
    void notifyError(Exception ex){Toast.makeText(this,"Operation failed: "+ex.getMessage(),Toast.LENGTH_LONG).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        try{
            if(request==BACKUP||request==PDF){
                try(java.io.InputStream in=new java.io.FileInputStream(pendingFile());java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
                    if(out==null)throw new java.io.IOException("Cannot open destination");
                    byte[] buf=new byte[8192];int len;while((len=in.read(buf))!=-1)out.write(buf,0,len);
                }
                Toast.makeText(this,"File saved",Toast.LENGTH_SHORT).show();
            }else if(request==RESTORE){
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){
                    if(in==null)throw new java.io.IOException("Cannot open backup");byte[] buf=new byte[8192];int len;
                    while((len=in.read(buf))!=-1){if(bytes.size()+len>10*1024*1024)throw new java.io.IOException("Backup exceeds 10 MB");bytes.write(buf,0,len);}
                }
                JSONArray a=new JSONArray(new String(bytes.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
                ArrayList<Note> incoming=new ArrayList<>();HashSet<String> ids=new HashSet<>();for(Note n:notes)ids.add(n.id);
                for(int i=0;i<a.length();i++){
                    JSONObject j=a.getJSONObject(i);if(!j.has("title")||!j.has("body"))throw new JSONException("Invalid notes backup");
                    Note n=new Note();n.id=j.optString("id",n.id);n.title=j.getString("title");n.body=j.getString("body");n.updated=j.optLong("updated",n.updated);n.pinned=j.optBoolean("pinned");n.color=Math.max(0,Math.min(4,j.optInt("color")));n.category=j.optString("category","General");
                    if(ids.add(n.id))incoming.add(n);
                }
                new AlertDialog.Builder(this).setTitle("Restore backup?").setMessage("Add "+incoming.size()+" new notes. Existing notes will not be overwritten.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{notes.addAll(incoming);persist();showHome();}).show();
            }
        }catch(Exception ex){notifyError(ex);}
    }
    void exportPdf(Note n){
        android.graphics.pdf.PdfDocument doc=new android.graphics.pdf.PdfDocument();
        try{
            android.text.TextPaint paint=new android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);paint.setColor(Color.BLACK);paint.setTextSize(12);
            String text=noteTitle(n)+"\n"+n.category+"\n\n"+n.body;
            android.text.StaticLayout layout=android.text.StaticLayout.Builder.obtain(text,0,text.length(),paint,515).setLineSpacing(3,1).build();
            int start=0,pageNo=1;
            while(start<layout.getLineCount()){
                int top=layout.getLineTop(start),end=start+1;
                while(end<layout.getLineCount()&&layout.getLineBottom(end)-top<=750)end++;
                android.graphics.pdf.PdfDocument.Page page=doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(595,842,pageNo++).create());
                android.graphics.Canvas canvas=page.getCanvas();canvas.save();canvas.clipRect(40,40,555,40+layout.getLineBottom(end-1)-top);canvas.translate(40,40-top);layout.draw(canvas);canvas.restore();doc.finishPage(page);start=end;
            }
            try(java.io.OutputStream out=new java.io.FileOutputStream(pendingFile())){doc.writeTo(out);}
            createDoc(PDF,"application/pdf","AW-Note.pdf");
        }catch(Exception ex){notifyError(ex);}finally{doc.close();}
    }

    void share(Note n) { Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,(n.title.isEmpty()?"":n.title+"\n\n")+n.body);startActivity(Intent.createChooser(i,"Share note")); }
    void delete(Note n) { new AlertDialog.Builder(this).setTitle("Delete note?").setMessage("This note will be permanently removed from this device.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{notes.remove(n);persist();if(editing){editing=false;hideKeyboard();showHome();}else renderList();}).show(); }
}
