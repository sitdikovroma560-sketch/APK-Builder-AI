package ru.roman.apkbuilderai;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import android.graphics.Color;
import java.io.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int PICK_HTML = 1001, SAVE_PROJECT = 1002;
    private String htmlContent = "";
    private TextView status, fileName;
    private WebView preview;
    private EditText description;
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(7,18,45));
        getWindow().setNavigationBarColor(Color.rgb(7,18,45));
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(18),dp(18),dp(18),dp(12)); root.setBackgroundColor(Color.rgb(8,18,43));
        TextView title = new TextView(this); title.setText("🔨 APK Builder AI"); title.setTextColor(Color.WHITE); title.setTextSize(25); title.setTypeface(null,1); root.addView(title);
        TextView sub = new TextView(this); sub.setText("Создавай Android-приложения из HTML"); sub.setTextColor(Color.rgb(170,200,245)); sub.setTextSize(14); root.addView(sub);
        Button pick = button("Выбрать HTML-файл"); root.addView(pick); pick.setOnClickListener(v -> { Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("text/html"); startActivityForResult(i,PICK_HTML); });
        fileName = new TextView(this); fileName.setText("Файл пока не выбран"); fileName.setTextColor(Color.LTGRAY); fileName.setPadding(0,dp(10),0,dp(10)); root.addView(fileName);
        TextView aiTitle = new TextView(this); aiTitle.setText("Создать по описанию"); aiTitle.setTextColor(Color.WHITE); aiTitle.setTextSize(18); aiTitle.setTypeface(null,1); root.addView(aiTitle);
        description = new EditText(this); description.setHint("Например: приложение для учёта расходов..."); description.setTextColor(Color.WHITE); description.setHintTextColor(Color.GRAY); description.setMinLines(2); description.setGravity(48); description.setBackgroundColor(Color.rgb(24,39,72)); root.addView(description);
        Button ai = button("Подготовить задание для ИИ"); root.addView(ai); ai.setOnClickListener(v -> { if(description.getText().toString().trim().isEmpty()) toast("Сначала напиши, какое приложение нужно"); else status.setText("Описание сохранено. ИИ подключим в следующей версии."); });
        TextView pt = new TextView(this); pt.setText("Предпросмотр HTML"); pt.setTextColor(Color.WHITE); pt.setTextSize(17); pt.setTypeface(null,1); root.addView(pt);
        preview = new WebView(this); preview.setBackgroundColor(Color.WHITE); preview.setWebViewClient(new WebViewClient()); preview.getSettings().setJavaScriptEnabled(true); root.addView(preview,new LinearLayout.LayoutParams(-1,0,1f));
        preview.loadData("<html><body style='font-family:sans-serif;padding:24px;color:#667'><h3>Здесь появится предпросмотр</h3><p>Выбери HTML-файл.</p></body></html>","text/html","UTF-8");
        Button export = button("Сформировать Android Gradle-проект"); root.addView(export); export.setOnClickListener(v -> { if(htmlContent.isEmpty()){toast("Сначала выбери HTML-файл");return;} Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/zip"); i.putExtra(Intent.EXTRA_TITLE,"APK-Builder-AI-Android-Project.zip"); startActivityForResult(i,SAVE_PROJECT); });
        status = new TextView(this); status.setText("Готов к работе • Версия 0.1"); status.setTextColor(Color.rgb(120,190,255)); root.addView(status); setContentView(root);
    }
    private Button button(String s){ Button b=new Button(this); b.setText(s); b.setAllCaps(false); b.setTextColor(Color.WHITE); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(20,105,245))); return b; }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){ super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK||data==null||data.getData()==null)return; Uri uri=data.getData(); if(requestCode==PICK_HTML){ try(InputStream in=getContentResolver().openInputStream(uri); ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);htmlContent=out.toString("UTF-8");fileName.setText("Выбран файл: "+queryName(uri));preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);status.setText("HTML загружен. Можно сформировать Gradle-проект.");}catch(Exception e){toast("Не удалось прочитать HTML: "+e.getMessage());}} else if(requestCode==SAVE_PROJECT){try{writeZip(uri);status.setText("Gradle-проект сохранён.");toast("Проект ZIP готов");}catch(Exception e){toast("Ошибка создания проекта: "+e.getMessage());}} }
    private String queryName(Uri uri){try(Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception ignored){}return "index.html";}
    private void add(ZipOutputStream z,String p,String s)throws Exception{z.putNextEntry(new ZipEntry(p));z.write(s.getBytes("UTF-8"));z.closeEntry();}
    private void writeZip(Uri dst)throws Exception{try(OutputStream raw=getContentResolver().openOutputStream(dst);ZipOutputStream z=new ZipOutputStream(raw)){
        add(z,"settings.gradle","pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\nrootProject.name='GeneratedApp'\ninclude ':app'\n");
        add(z,"build.gradle","plugins { id 'com.android.application' version '8.7.3' apply false }\n");
        add(z,"gradle.properties","org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n");
        add(z,"app/build.gradle","plugins { id 'com.android.application' }\nandroid { namespace 'ru.roman.generatedapp'; compileSdk 35; defaultConfig { applicationId 'ru.roman.generatedapp'; minSdk 23; targetSdk 28; versionCode 1; versionName '1.0' } }\n");
        add(z,"app/src/main/AndroidManifest.xml","<manifest xmlns:android='http://schemas.android.com/apk/res/android'><uses-permission android:name='android.permission.INTERNET'/><application android:label='Generated App' android:theme='@android:style/Theme.Material.Light.NoActionBar'><activity android:name='.MainActivity' android:exported='true'><intent-filter><action android:name='android.intent.action.MAIN'/><category android:name='android.intent.category.LAUNCHER'/></intent-filter></activity></application></manifest>\n");
        add(z,"app/src/main/java/ru/roman/generatedapp/MainActivity.java","package ru.roman.generatedapp;\nimport android.app.*;import android.os.*;import android.webkit.*;\npublic class MainActivity extends Activity { public void onCreate(Bundle b){super.onCreate(b); WebView w=new WebView(this); w.getSettings().setJavaScriptEnabled(true); setContentView(w); w.loadUrl(\"file:///android_asset/index.html\");} }\n");
        add(z,"app/src/main/assets/index.html",htmlContent);
        add(z,"README.md","# Generated Android project\n\nThis project wraps the imported HTML in an Android WebView. Build with Android Gradle Plugin 8.7.3 and JDK 17: gradle assembleDebug.\n");
    }}
}
