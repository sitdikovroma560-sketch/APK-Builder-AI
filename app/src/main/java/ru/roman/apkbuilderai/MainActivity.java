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
import android.view.ViewGroup;
import java.io.*;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int PICK_HTML=1001, SAVE_PROJECT=1002;
    private String htmlContent="";
    private EditText description, appName;
    private TextView status, fileName;
    private WebView preview;
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density);}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(7,18,45));
        getWindow().setNavigationBarColor(Color.rgb(7,18,45));
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(18),dp(18),dp(18),dp(16)); root.setBackgroundColor(Color.rgb(8,18,43)); scroll.addView(root);
        TextView title=text("🔨 APK Builder AI 2.0",25,Color.WHITE,true); root.addView(title);
        TextView sub=text("Создай приложение, подготовь проект и собери APK в облаке",14,Color.rgb(170,200,245),false); root.addView(sub);
        section(root,"1. Создание приложения");
        appName=edit("Название приложения", "Моё приложение"); root.addView(appName);
        description=edit("Опиши, что должно быть в приложении","Например: список дел с добавлением задач и отметкой выполненных"); description.setMinLines(3); root.addView(description);
        Button generate=button("✨ Создать приложение по описанию"); root.addView(generate);
        generate.setOnClickListener(v->{String d=description.getText().toString().trim();if(d.isEmpty()){toast("Сначала напиши описание");return;}htmlContent=makeHtml(cleanName(appName.getText().toString()),d);preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);fileName.setText("Создано из описания: "+d);status.setText("Черновик приложения создан. Проверь предпросмотр и экспортируй проект.");});
        section(root,"2. Или импортируй готовый HTML");
        Button pick=button("📂 Выбрать HTML-файл");root.addView(pick);pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/html");startActivityForResult(i,PICK_HTML);});
        fileName=text("Файл не выбран",13,Color.LTGRAY,false);root.addView(fileName);
        section(root,"3. Предпросмотр");
        preview=new WebView(this);preview.setBackgroundColor(Color.WHITE);preview.setWebViewClient(new WebViewClient());preview.getSettings().setJavaScriptEnabled(true);root.addView(preview,new LinearLayout.LayoutParams(-1,dp(360)));
        preview.loadData(defaultPreview(),"text/html","UTF-8");
        section(root,"4. Получить Android-проект");
        TextView help=text("Экспорт создаст ZIP-проект. Затем загрузи его в GitHub → APK-Builder-AI → build-input/project.zip. GitHub Actions соберёт APK в облаке.",13,Color.rgb(190,205,230),false);root.addView(help);
        Button export=button("📦 Экспортировать проект ZIP");root.addView(export);export.setOnClickListener(v->{if(htmlContent.isEmpty()){toast("Сначала создай приложение или выбери HTML");return;}Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(Intent.EXTRA_TITLE,"Android-project.zip");startActivityForResult(i,SAVE_PROJECT);});
        status=text("Готов к работе",13,Color.rgb(120,190,255),false);root.addView(status);
        setContentView(scroll);
    }
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,1);t.setPadding(0,dp(7),0,dp(7));return t;}
    private void section(LinearLayout r,String s){r.addView(text(s,18,Color.WHITE,true));}
    private EditText edit(String hint,String value){EditText e=new EditText(this);e.setSingleLine(false);e.setText(value);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.GRAY);e.setPadding(dp(12),dp(8),dp(12),dp(8));e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(70,130,220)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);e.setLayoutParams(p);return e;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(20,105,245)));return b;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private String cleanName(String s){s=s==null?"":s.trim();return s.isEmpty()?"Моё приложение":s.replace("<","").replace(">","");}
    private String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    private String defaultPreview(){return "<html><body style='font-family:sans-serif;padding:24px;color:#667'><h2>Предпросмотр</h2><p>Создай приложение по описанию или импортируй HTML.</p></body></html>";}
    private String makeHtml(String name,String prompt){
        String p=esc(prompt),n=esc(name),lower=prompt.toLowerCase(Locale.ROOT);
        String body;
        if(lower.contains("задач")||lower.contains("дел")||lower.contains("список")){
            body="<div class='card'><form id='f'><input id='task' placeholder='Новая задача' required><button>Добавить</button></form><ul id='list'></ul></div><script>document.getElementById('f').onsubmit=e=>{e.preventDefault();let x=document.createElement('li');let c=document.createElement('input');c.type='checkbox';let s=document.createElement('span');s.textContent=document.getElementById('task').value;c.onchange=()=>s.classList.toggle('done',c.checked);x.append(c,s);document.getElementById('list').append(x);document.getElementById('task').value='';};</script>";
        } else if(lower.contains("замет")||lower.contains("текст")){
            body="<div class='card'><textarea id='note' placeholder='Пиши заметку здесь...'></textarea><p><button onclick='document.getElementById(&quot;saved&quot;).textContent=&quot;Заметка сохранена на экране&quot;'>Сохранить</button></p><p id='saved'></p></div>";
        } else if(lower.contains("калькулятор")||lower.contains("считать")||lower.contains("расч")){
            body="<div class='card'><input id='a' type='number' placeholder='Первое число'><input id='b' type='number' placeholder='Второе число'><button onclick='out.textContent=(+a.value)+(+b.value)'>Сложить</button><h2 id='out'>Результат</h2></div>";
        } else {
            body="<div class='card'><h2>Главная</h2><p>Это стартовая версия приложения, созданная по твоему описанию.</p><p>Дальше можно добавлять экраны и функции, уточняя требования.</p><button onclick='document.getElementById(&quot;msg&quot;).textContent=&quot;Кнопка работает!&quot;'>Проверить кнопку</button><p id='msg'></p></div>";
        }
        return "<!doctype html><html lang='ru'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>"+n+"</title><style>*{box-sizing:border-box}body{margin:0;background:#eef3fb;font-family:Arial,sans-serif;color:#14213d;padding:22px}.head{background:#155eef;color:white;padding:22px;border-radius:18px;margin-bottom:18px}h1{margin:0 0 8px}.card{background:white;padding:18px;border-radius:16px;box-shadow:0 5px 22px #172b4d18}input,textarea{width:100%;padding:13px;margin:6px 0;border:1px solid #ccd5e4;border-radius:10px;font-size:16px}textarea{min-height:130px}button{background:#155eef;color:white;border:0;border-radius:10px;padding:12px 18px;font-size:16px}li{padding:10px 0}.done{text-decoration:line-through;color:#899}small{color:#dbe7ff}</style><body><header class='head'><h1>"+n+"</h1><small>Создано в APK Builder AI</small></header><p>"+p+"</p>"+body+"</body></html>";
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();if(requestCode==PICK_HTML){try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int x;while((x=in.read(b))>0)out.write(b,0,x);htmlContent=out.toString("UTF-8");fileName.setText("Импортировано: "+queryName(uri));preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);status.setText("HTML загружен. Можно экспортировать Android-проект.");}catch(Exception e){toast("Ошибка чтения: "+e.getMessage());}}else if(requestCode==SAVE_PROJECT){try{writeZip(uri);status.setText("ZIP-проект сохранён. Следующий шаг — облачная сборка.");toast("Проект ZIP готов");}catch(Exception e){toast("Ошибка ZIP: "+e.getMessage());}}}
    private String queryName(Uri u){try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception ignored){}return "index.html";}
    private void add(ZipOutputStream z,String p,String s)throws Exception{z.putNextEntry(new ZipEntry(p));z.write(s.getBytes("UTF-8"));z.closeEntry();}
    private void writeZip(Uri dst)throws Exception{String pkg="ru.roman.generatedapp";String label=esc(cleanName(appName.getText().toString()));try(OutputStream raw=getContentResolver().openOutputStream(dst);ZipOutputStream z=new ZipOutputStream(raw)){
        add(z,"settings.gradle","pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\nrootProject.name='GeneratedApp'\ninclude ':app'\n");
        add(z,"build.gradle","plugins { id 'com.android.application' version '8.7.3' apply false }\n");
        add(z,"gradle.properties","org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n");
        add(z,"app/build.gradle","plugins { id 'com.android.application' }\nandroid { namespace '"+pkg+"'; compileSdk 35; defaultConfig { applicationId '"+pkg+"'; minSdk 23; targetSdk 28; versionCode 1; versionName '1.0' } }\n");
        add(z,"app/src/main/AndroidManifest.xml","<manifest xmlns:android='http://schemas.android.com/apk/res/android'><uses-permission android:name='android.permission.INTERNET'/><application android:label='"+label+"' android:theme='@android:style/Theme.Material.Light.NoActionBar'><activity android:name='.MainActivity' android:exported='true'><intent-filter><action android:name='android.intent.action.MAIN'/><category android:name='android.intent.category.LAUNCHER'/></intent-filter></activity></application></manifest>\n");
        add(z,"app/src/main/java/ru/roman/generatedapp/MainActivity.java","package ru.roman.generatedapp;\nimport android.app.*;import android.os.*;import android.webkit.*;\npublic class MainActivity extends Activity { public void onCreate(Bundle b){super.onCreate(b); WebView w=new WebView(this); w.getSettings().setJavaScriptEnabled(true); setContentView(w); w.loadUrl(\"file:///android_asset/index.html\");} }\n");
        add(z,"app/src/main/assets/index.html",htmlContent);
        add(z,"README.md","# "+label+"\n\nAndroid project generated by APK Builder AI. Build with JDK 17 and Android Gradle Plugin 8.7.3: gradle assembleDebug.\n");
    }}
}