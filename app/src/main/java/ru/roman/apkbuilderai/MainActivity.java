package ru.roman.apkbuilderai;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.provider.MediaStore;
import android.webkit.*;
import android.widget.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.content.res.ColorStateList;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.util.*;
import java.util.zip.*;
import android.util.Base64;

public class MainActivity extends Activity {
    private static final int PICK_HTML=1001;
    private static final String REPO="sitdikovroma560-sketch/APK-Builder-AI";
    private static final String PREF="builder_secure";
    private static final String KEY_ALIAS="apk_builder_token_key";
    private String htmlContent="";
    private String buildHtml="", buildAppName="";
    private EditText description, appName;
    private TextView status,fileName,progressText;
    private WebView preview;
    private Button buildButton;
    private ProgressBar progress;
    private LinearLayout root;
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density);}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(8,15,34));
        getWindow().setNavigationBarColor(Color.rgb(8,15,34));
        buildUi();
    }
    private void buildUi(){
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(16),dp(18),dp(24));root.setBackgroundColor(Color.rgb(8,15,34));scroll.addView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setOrientation(0);
        TextView logo=text("🔨",30,Color.WHITE,true);top.addView(logo);
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setPadding(dp(10),0,0,0);
        brand.addView(text("APK Builder AI",23,Color.WHITE,true));brand.addView(text("СОЗДАНИЕ ANDROID-ПРИЛОЖЕНИЙ",10,0xff8da9d6,true));top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button settings=button("⚙");settings.setMinWidth(dp(48));top.addView(settings);settings.setOnClickListener(v->showTokenDialog());
        root.addView(top);
        TextView intro=text("Создай приложение и получи готовый APK прямо здесь. Сборка выполняется автоматически в облаке.",14,0xffb7c8e5,false);intro.setPadding(0,dp(10),0,dp(16));root.addView(intro);
        section("01  СОЗДАНИЕ");
        appName=edit("Название приложения","Моё приложение");root.addView(appName);
        description=edit("Опиши идею приложения","Например: список дел с добавлением задач и отметкой выполненных");description.setMinLines(3);root.addView(description);
        Button generate=button("✨  Создать черновик");root.addView(generate);generate.setOnClickListener(v->{
            String d=description.getText().toString().trim();if(d.isEmpty()){toast("Сначала напиши описание");return;}
            htmlContent=makeHtml(cleanName(appName.getText().toString()),d);
            preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);
            fileName.setText("Черновик создан по описанию");setStatus("Проверь предпросмотр. Затем можно собрать APK.");
        });
        section("02  ИМПОРТ HTML");
        Button pick=buttonSecondary("📂  Выбрать HTML-файл");root.addView(pick);pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/html");startActivityForResult(i,PICK_HTML);});
        fileName=text("Файл не выбран",12,0xff9eb1d1,false);root.addView(fileName);
        section("03  ПРЕДПРОСМОТР");
        LinearLayout previewCard=card();preview=new WebView(this);preview.setBackgroundColor(Color.WHITE);preview.setWebViewClient(new WebViewClient());preview.getSettings().setJavaScriptEnabled(true);previewCard.addView(preview,new LinearLayout.LayoutParams(-1,dp(330)));root.addView(previewCard);preview.loadData(defaultPreview(),"text/html","UTF-8");
        section("04  ОБЛАЧНАЯ СБОРКА");
        TextView note=text("Одна кнопка — и приложение само отправит проект на сборку, дождётся результата и сохранит APK в папку «Загрузки».",13,0xffb7c8e5,false);root.addView(note);
        buildButton=button("🚀  СОБРАТЬ APK");LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(56));bp.topMargin=dp(12);root.addView(buildButton,bp);buildButton.setOnClickListener(v->startBuild());
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(0);progress.setVisibility(View.GONE);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(7)));
        progressText=text("",12,0xff9eb1d1,false);root.addView(progressText);
        status=text("Готов к работе",13,0xff72b7ff,true);status.setPadding(0,dp(12),0,dp(4));root.addView(status);
        TextView foot=text("APK Builder AI • облачная сборка через GitHub Actions",10,0xff63799f,false);foot.setGravity(Gravity.CENTER);foot.setPadding(0,dp(22),0,0);root.addView(foot);
        setContentView(scroll);
    }
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(5),0,dp(5));return t;}
    private void section(String s){TextView t=text(s,13,0xff75aaff,true);t.setPadding(0,dp(20),0,dp(9));root.addView(t);}
    private LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(8),dp(8),dp(8),dp(8));c.setBackgroundColor(Color.WHITE);return c;}
    private EditText edit(String hint,String value){EditText e=new EditText(this);e.setText(value);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(0xff7185a7);e.setTextSize(15);e.setPadding(dp(14),dp(10),dp(14),dp(10));e.setBackgroundTintList(ColorStateList.valueOf(0xff3976d8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);e.setLayoutParams(p);return e;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(15);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(ColorStateList.valueOf(0xff1769e8));return b;}
    private Button buttonSecondary(String s){Button b=button(s);b.setBackgroundTintList(ColorStateList.valueOf(0xff243b61));return b;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void setStatus(String s){status.setText(s);}
    private String cleanName(String s){s=s==null?"":s.trim();return s.isEmpty()?"Моё приложение":s.replace("<","").replace(">","");}
    private String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    private String defaultPreview(){return "<html><body style='font-family:sans-serif;padding:24px;color:#667'><h2>Предпросмотр</h2><p>Создай приложение по описанию или импортируй HTML.</p></body></html>";}
    private String makeHtml(String name,String prompt){
        String p=esc(prompt),n=esc(name),lower=prompt.toLowerCase(Locale.ROOT),body;
        if(lower.contains("задач")||lower.contains("дел")||lower.contains("список")){
            body="<div class='card'><form id='f'><input id='task' placeholder='Новая задача' required><button>Добавить</button></form><ul id='list'></ul></div><script>document.getElementById('f').onsubmit=e=>{e.preventDefault();let x=document.createElement('li');let c=document.createElement('input');c.type='checkbox';let s=document.createElement('span');s.textContent=document.getElementById('task').value;c.onchange=()=>s.classList.toggle('done',c.checked);x.append(c,s);document.getElementById('list').append(x);document.getElementById('task').value='';};</script>";
        }else if(lower.contains("замет")||lower.contains("текст")){
            body="<div class='card'><textarea id='note' placeholder='Пиши заметку здесь...'></textarea><p><button onclick='document.getElementById(&quot;saved&quot;).textContent=&quot;Заметка сохранена на экране&quot;'>Сохранить</button></p><p id='saved'></p></div>";
        }else if(lower.contains("калькулятор")||lower.contains("считать")||lower.contains("расч")){
            body="<div class='card'><input id='a' type='number' placeholder='Первое число'><input id='b' type='number' placeholder='Второе число'><button onclick='document.getElementById(&quot;out&quot;).textContent=(+document.getElementById(&quot;a&quot;).value)+(+document.getElementById(&quot;b&quot;).value)'>Сложить</button><h2 id='out'>Результат</h2></div>";
        }else{
            body="<div class='card'><h2>Главная</h2><p>Это стартовая версия приложения, созданная по твоему описанию.</p><button onclick='document.getElementById(&quot;msg&quot;).textContent=&quot;Кнопка работает!&quot;'>Проверить кнопку</button><p id='msg'></p></div>";
        }
        return "<!doctype html><html lang='ru'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>"+n+"</title><style>*{box-sizing:border-box}body{margin:0;background:#eef3fb;font-family:Arial,sans-serif;color:#14213d;padding:22px}.head{background:#155eef;color:white;padding:22px;border-radius:18px;margin-bottom:18px}h1{margin:0 0 8px}.card{background:white;padding:18px;border-radius:16px;box-shadow:0 5px 22px #172b4d18}input,textarea{width:100%;padding:13px;margin:6px 0;border:1px solid #ccd5e4;border-radius:10px;font-size:16px}textarea{min-height:130px}button{background:#155eef;color:white;border:0;border-radius:10px;padding:12px 18px;font-size:16px}li{padding:10px 0}.done{text-decoration:line-through;color:#899}small{color:#dbe7ff}</style><body><header class='head'><h1>"+n+"</h1><small>Создано в APK Builder AI</small></header><p>"+p+"</p>"+body+"</body></html>";
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();if(requestCode==PICK_HTML){try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int x;while((x=in.read(b))>0)out.write(b,0,x);htmlContent=out.toString("UTF-8");fileName.setText("Импортировано: "+queryName(uri));preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);setStatus("HTML загружен. Можно собирать APK.");}catch(Exception e){toast("Ошибка чтения: "+e.getMessage());}}
    }
    private String queryName(Uri u){try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception ignored){}return "index.html";}

    private void showTokenDialog(){
        EditText token=new EditText(this);token.setSingleLine(true);token.setHint("github_pat_…");token.setInputType(129);
        new AlertDialog.Builder(this).setTitle("Подключение GitHub").setMessage("Один раз добавь Fine-grained Personal Access Token для репозитория APK-Builder-AI. Нужны права Contents: Read and write и Actions: Read. Токен хранится зашифрованным на этом устройстве. Не отправляй его никому.").setView(token)
        .setPositiveButton("Сохранить", (d,w)->{String value=token.getText().toString().trim();if(value.isEmpty()){toast("Токен не введён");return;}try{saveToken(value);toast("Подключение сохранено");}catch(Exception e){toast("Не удалось сохранить токен");}})
        .setNeutralButton("Удалить токен",(d,w)->{getSharedPreferences(PREF,0).edit().clear().apply();toast("Токен удалён");})
        .setNegativeButton("Отмена",null).show();
    }
    private void saveToken(String value)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(KEY_ALIAS)){KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());kg.generateKey();}
        SecretKey key=((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS,null)).getSecretKey();Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key);byte[] encrypted=c.doFinal(value.getBytes("UTF-8"));
        getSharedPreferences(PREF,0).edit().putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("token",Base64.encodeToString(encrypted,Base64.NO_WRAP)).apply();
    }
    private String readToken()throws Exception{
        android.content.SharedPreferences p=getSharedPreferences(PREF,0);String iv=p.getString("iv",null),data=p.getString("token",null);if(iv==null||data==null)return null;
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);SecretKey key=((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS,null)).getSecretKey();Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));return new String(c.doFinal(Base64.decode(data,Base64.NO_WRAP)),"UTF-8");
    }
    private void startBuild(){
        if(htmlContent==null||htmlContent.trim().isEmpty()){toast("Сначала создай приложение или импортируй HTML");return;}
        try{if(readToken()==null){showTokenDialog();return;}}catch(Exception e){showTokenDialog();return;}
        buildHtml=htmlContent;buildAppName=cleanName(appName.getText().toString());
        buildButton.setEnabled(false);progress.setVisibility(View.VISIBLE);progress.setProgress(5);progressText.setText("Подготавливаю Android-проект…");setStatus("Подключаюсь к облачной сборке…");
        new BuildTask().execute();
    }
    private class BuildTask extends AsyncTask<Void,String,BuildResult>{
        protected BuildResult doInBackground(Void...v){try{return buildCloud();}catch(Exception e){return new BuildResult(null,e.getMessage());}}
        protected void onProgressUpdate(String...s){progressText.setText(s[0]);if(s.length>1)progress.setProgress(Integer.parseInt(s[1]));}
        protected void onPostExecute(BuildResult r){buildButton.setEnabled(true);if(r.error!=null){setStatus("Ошибка сборки");progressText.setText(r.error);toast("Сборка не завершилась. Подробности ниже.");}else{progress.setProgress(100);progressText.setText("APK сохранён: "+r.path);setStatus("Готово! APK находится в папке «Загрузки».");toast("APK успешно собран и сохранён в Загрузки");}}
    }
    private static class BuildResult{String path,error;BuildResult(String p,String e){path=p;error=e;}}
    private JSONObject api(String method,String endpoint,String token,JSONObject body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com"+endpoint).openConnection();c.setRequestMethod(method);c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes("UTF-8"));}}
        int code=c.getResponseCode();InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();String response=readAll(in);c.disconnect();if(code<200||code>=300)throw new IOException("GitHub API "+code+": "+response);return response.isEmpty()?new JSONObject():new JSONObject(response);
    }
    private String readAll(InputStream in)throws Exception{if(in==null)return "";try(BufferedReader r=new BufferedReader(new InputStreamReader(in,"UTF-8"))){StringBuilder b=new StringBuilder();String line;while((line=r.readLine())!=null)b.append(line);return b.toString();}}
    private BuildResult buildCloud()throws Exception{
        String token=readToken();String projectZip=makeProjectZip();
        publishProgress("Отправляю проект в GitHub…","12");
        String path="/repos/"+REPO+"/contents/build-input/project.zip";
        JSONObject old=null;try{old=api("GET",path,token,null);}catch(Exception ignored){}
        JSONObject put=new JSONObject();put.put("message","APK Builder AI: upload project for cloud build");put.put("content",Base64.encodeToString(projectZip,Base64.NO_WRAP));put.put("branch","main");if(old!=null&&old.has("sha"))put.put("sha",old.getString("sha"));
        JSONObject saved=api("PUT",path,token,put);String commit=saved.getJSONObject("commit").getString("sha");
        publishProgress("Проект отправлен. Запускаю сборку…","22");
        long start=System.currentTimeMillis();JSONObject run=null;
        while(System.currentTimeMillis()-start<180000){
            JSONObject runs=api("GET","/repos/"+REPO+"/actions/runs?branch=main&event=push&per_page=10",token,null);JSONArray arr=runs.getJSONArray("workflow_runs");
            for(int i=0;i<arr.length();i++){JSONObject candidate=arr.getJSONObject(i);if(commit.equals(candidate.optString("head_sha"))){run=candidate;break;}}
            if(run!=null&&"completed".equals(run.optString("status")))break;
            Thread.sleep(3000);publishProgress("Облачная сборка выполняется…","45");
        }
        if(run==null)throw new IOException("Не удалось найти запуск сборки за 3 минуты.");if(!"completed".equals(run.optString("status")))throw new IOException("Сборка ещё выполняется. Попробуй проверить позже.");if(!"success".equals(run.optString("conclusion")))throw new IOException("GitHub Actions завершил сборку с ошибкой. Проверь проект и повтори.");
        publishProgress("Сборка готова. Получаю APK…","75");
        JSONObject arts=api("GET","/repos/"+REPO+"/actions/runs/"+run.getLong("id")+"/artifacts",token,null);JSONArray artifacts=arts.getJSONArray("artifacts");String download=null;
        for(int i=0;i<artifacts.length();i++){JSONObject a=artifacts.getJSONObject(i);if("generated-android-apk".equals(a.optString("name"))&&!a.optBoolean("expired")){download=a.getString("archive_download_url");break;}}
        if(download==null)throw new IOException("Артефакт APK не найден в результате сборки.");
        publishProgress("Скачиваю APK на устройство…","88");
        byte[] zip=downloadArtifact(download,token);String savedPath=extractAndSaveApk(zip);
        return new BuildResult(savedPath,null);
    }
    private byte[] makeProjectZip()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();ZipOutputStream z=new ZipOutputStream(bytes);String pkg="ru.roman.generatedapp";String label=xml(buildAppName);
        add(z,"settings.gradle","pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\nrootProject.name='GeneratedApp'\ninclude ':app'\n");
        add(z,"build.gradle","plugins { id 'com.android.application' version '8.7.3' apply false }\n");
        add(z,"gradle.properties","org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n");
        add(z,"app/build.gradle","plugins { id 'com.android.application' }\nandroid { namespace '"+pkg+"'; compileSdk 35; defaultConfig { applicationId '"+pkg+"'; minSdk 23; targetSdk 28; versionCode 1; versionName '1.0' } }\n");
        add(z,"app/src/main/AndroidManifest.xml","<manifest xmlns:android='http://schemas.android.com/apk/res/android'><application android:label='"+label+"' android:theme='@android:style/Theme.Material.Light.NoActionBar'><activity android:name='.MainActivity' android:exported='true'><intent-filter><action android:name='android.intent.action.MAIN'/><category android:name='android.intent.category.LAUNCHER'/></intent-filter></activity></application></manifest>\n");
        add(z,"app/src/main/java/ru/roman/generatedapp/MainActivity.java","package ru.roman.generatedapp;\nimport android.app.*;import android.os.*;import android.webkit.*;\npublic class MainActivity extends Activity { public void onCreate(Bundle b){super.onCreate(b); WebView w=new WebView(this); w.getSettings().setJavaScriptEnabled(true); setContentView(w); w.loadUrl(\"file:///android_asset/index.html\");} }\n");
        add(z,"app/src/main/assets/index.html",buildHtml);add(z,"README.md","# "+label+"\n\nGenerated by APK Builder AI.\n");z.close();return bytes.toByteArray();
    }
    private String xml(String s){return s.replace("&","&amp;").replace("\"","&quot;").replace("'","&apos;").replace("<","&lt;").replace(">","&gt;");}
    private void add(ZipOutputStream z,String p,String s)throws Exception{z.putNextEntry(new ZipEntry(p));z.write(s.getBytes("UTF-8"));z.closeEntry();}
    private byte[] downloadArtifact(String url,String token)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/vnd.github+json");int code=c.getResponseCode();String loc=c.getHeaderField("Location");c.disconnect();
        if((code==302||code==301||code==307||code==308)&&loc!=null){c=(HttpURLConnection)new URL(loc).openConnection();c.setConnectTimeout(30000);c.setReadTimeout(60000);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toByteArray();}}
        throw new IOException("Не удалось скачать артефакт (HTTP "+code+").");
    }
    private String extractAndSaveApk(byte[] zipped)throws Exception{
        ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(zipped));ZipEntry e;byte[] apk=null;
        while((e=in.getNextEntry())!=null){if(e.getName().endsWith(".apk")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)out.write(b,0,n);apk=out.toByteArray();break;}}in.close();
        if(apk==null)throw new IOException("В ZIP-артефакте нет APK-файла.");
        String filename="APK-"+System.currentTimeMillis()+".apk";ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,filename);values.put(MediaStore.Downloads.MIME_TYPE,"application/vnd.android.package-archive");values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS);
        Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(uri==null)throw new IOException("Не удалось сохранить APK в Загрузки.");
        try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(apk);}return "Загрузки/"+filename;
    }
}