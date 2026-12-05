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
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
    private static final int PICK_HTML=1001, PICK_ICON=1002;
    private static final String REPO_NAME="apk-builder-projects";
    // Replace with the public Client ID from your GitHub OAuth App before releasing the APK.
    private static final String GITHUB_CLIENT_ID="Ov23liDkrKQSzswjoRE5";
    private static final String PREF="builder_secure";
    private static final String KEY_ALIAS="apk_builder_token_key";
    private String htmlContent="";
    private String activeProjectId="";
    private static final String PROJECTS_KEY="projects_json";
    private String buildHtml="", buildAppName="", buildPackageId="", buildIconBase64="";
    private EditText description, appName;
    private TextView status,fileName,progressText;
    private WebView preview;
    private Button buildButton;
    private ProgressBar progress;
    private LinearLayout root;
    private LocalLlm localLlm;
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density);}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(8,15,34));
        getWindow().setNavigationBarColor(Color.rgb(8,15,34));
        showHome();
    }
    @Override protected void onDestroy(){if(localLlm!=null)localLlm.close();super.onDestroy();}
    private JSONArray projects(){ try{return new JSONArray(getSharedPreferences(PREF,0).getString(PROJECTS_KEY,"[]"));}catch(Exception e){return new JSONArray();} }
    private void saveProjects(JSONArray a){getSharedPreferences(PREF,0).edit().putString(PROJECTS_KEY,a.toString()).apply();}
    private JSONObject findProject(String id){JSONArray a=projects();for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null&&id.equals(p.optString("id")))return p;}return null;}
    private void saveActiveProject(){if(activeProjectId==null||activeProjectId.isEmpty())return;JSONArray a=projects();for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null&&activeProjectId.equals(p.optString("id"))){try{p.put("name",cleanName(appName==null? p.optString("name"):appName.getText().toString()));p.put("description",description==null?p.optString("description"):description.getText().toString());p.put("html",htmlContent);if(!p.has("packageId"))p.put("packageId",makePackageId(p.optString("name"),p.optString("id")));p.put("updated",System.currentTimeMillis());p.put("status",htmlContent.isEmpty()?"Черновик проекта":"Черновик приложения");}catch(Exception ignored){}break;}}saveProjects(a);}
    private void createProjectDialog(){EditText e=edit("Название проекта","Мой новый проект");new AlertDialog.Builder(this).setTitle("Новый проект").setMessage("Проект появится в истории сразу после создания.").setView(e).setPositiveButton("Создать",(d,w)->{String id=UUID.randomUUID().toString();JSONObject p=new JSONObject();try{p.put("id",id);p.put("name",cleanName(e.getText().toString()));p.put("description","");p.put("html","");p.put("status","Новый проект");p.put("packageId",makePackageId(p.optString("name"),id));p.put("icon","");p.put("updated",System.currentTimeMillis());JSONArray a=projects();a.put(p);saveProjects(a);}catch(Exception ignored){}activeProjectId=id;htmlContent="";buildUi();}).setNegativeButton("Отмена",null).show();}
    private void openProject(String id){activeProjectId=id;JSONObject p=findProject(id);if(p!=null)htmlContent=p.optString("html","");buildUi();}
    private void showHome(){
        LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setPadding(dp(20),dp(26),dp(20),dp(24));page.setBackgroundColor(Color.rgb(8,15,34));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);Button menu=buttonSecondary("☰");menu.setMinWidth(dp(48));header.addView(menu);TextView logo=text("🤖  APK Builder AI",23,Color.WHITE,true);LinearLayout.LayoutParams hl=new LinearLayout.LayoutParams(0,-2,1);hl.leftMargin=dp(10);header.addView(logo,hl);page.addView(header);menu.setOnClickListener(v->showProjectDrawer());
        page.addView(text("Твои проекты — в одном месте",14,0xffa9bddf,false));
        String user=getSharedPreferences(PREF,0).getString("github_user",null);
        LinearLayout account=card();account.setBackgroundColor(0xff142746);account.setPadding(dp(14),dp(12),dp(14),dp(12));
        account.addView(text(user==null?"GitHub не подключён":"GitHub подключён: "+user,15,Color.WHITE,true));
        Button login=button(user==null?"Войти через GitHub":"Аккаунт GitHub");account.addView(login);login.setOnClickListener(v->showAccountDialog());page.addView(account);
        Button create=button("＋  Создать новый проект");LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(54));cp.topMargin=dp(22);page.addView(create,cp);create.setOnClickListener(v->{if(getSharedPreferences(PREF,0).getString("github_user",null)==null){new AlertDialog.Builder(this).setTitle("Сначала подключи GitHub").setMessage("Войди через GitHub, чтобы сохранять проекты и собирать APK.").setPositiveButton("Войти",(d,w)->startGitHubLogin()).setNegativeButton("Отмена",null).show();}else createProjectDialog();});
        page.addView(text("ИСТОРИЯ ПРОЕКТОВ",13,0xff75aaff,true));JSONArray a=projects();
        if(a.length()==0)page.addView(text("Пока проектов нет. Нажми «Создать новый проект».",13,0xff9eb1d1,false));
        for(int i=a.length()-1;i>=0;i--){JSONObject p=a.optJSONObject(i);if(p==null)continue;String id=p.optString("id"),name=p.optString("name","Новый проект"),st=p.optString("status","Проект");LinearLayout item=card();item.setBackgroundColor(0xff142746);item.setPadding(dp(12),dp(8),dp(12),dp(8));TextView n=text("📁  "+name,16,Color.WHITE,true);item.addView(n);item.addView(text(st,12,0xff9eb1d1,false));Button open=buttonSecondary("Открыть проект");item.addView(open);open.setOnClickListener(v->openProject(id));LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,-2);ip.topMargin=dp(10);page.addView(item,ip);}
        ScrollView homeScroll=new ScrollView(this);homeScroll.setFillViewport(true);homeScroll.addView(page);setContentView(homeScroll);
    }
    private void showProjectDrawer(){
        JSONArray a=projects();ArrayList<String> labels=new ArrayList<>();ArrayList<String> ids=new ArrayList<>();
        labels.add("＋  Создать новый проект");ids.add("__new__");
        for(int i=a.length()-1;i>=0;i--){JSONObject p=a.optJSONObject(i);if(p!=null){labels.add("▣  "+p.optString("name","Новый проект")+"  ·  "+p.optString("status","Черновик"));ids.add(p.optString("id"));}}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Мои проекты").setItems(labels.toArray(new String[0]),(d,which)->{if("__new__".equals(ids.get(which)))createProjectDialog();else openProject(ids.get(which));}).setNegativeButton("Закрыть",null).create();
        dialog.show();
    }
    private void buildUi(){
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(16),dp(18),dp(24));root.setBackgroundColor(Color.rgb(8,15,34));scroll.addView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setOrientation(0);
        TextView logo=text("🤖",30,Color.WHITE,true);top.addView(logo);
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setPadding(dp(10),0,0,0);
        brand.addView(text("APK Builder AI",23,Color.WHITE,true));brand.addView(text("СОЗДАНИЕ ANDROID-ПРИЛОЖЕНИЙ",10,0xff8da9d6,true));top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button settings=button("⚙");settings.setMinWidth(dp(48));top.addView(settings);settings.setText("GitHub");settings.setTextSize(12);settings.setOnClickListener(v->showAccountDialog());
        Button back=buttonSecondary("←  Мои проекты");top.addView(back);back.setOnClickListener(v->{saveActiveProject();showHome();});
        root.addView(top);
        TextView intro=text("Опиши идею — встроенная нейросеть создаст HTML/CSS/JS прямо на устройстве. После этого можно собрать APK.",14,0xffb7c8e5,false);intro.setPadding(0,dp(10),0,dp(16));root.addView(intro);
        section("01  СОЗДАНИЕ С ЛОКАЛЬНЫМ ИИ");
        appName=edit("Название приложения","Моё приложение");root.addView(appName);
        description=edit("Опиши идею приложения","Например: список дел с добавлением задач и отметкой выполненных");description.setMinLines(3);root.addView(description);
        Button generate=button("✨  Создать приложение с ИИ");root.addView(generate);generate.setOnClickListener(v->startAiGeneration(generate));
        section("02  ИКОНКА И РЕДАКТИРОВАНИЕ");
        Button iconPick=buttonSecondary("🖼  Выбрать иконку из галереи");root.addView(iconPick);
        TextView iconInfo=text("Иконка будет добавлена только в APK этого проекта.",12,0xff9eb1d1,false);root.addView(iconInfo);
        iconPick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");startActivityForResult(i,PICK_ICON);});
        Button editHtml=buttonSecondary("✏️  Редактировать HTML-код");root.addView(editHtml);
        editHtml.setOnClickListener(v->editHtmlDialog());
        section("03  ИМПОРТ HTML");
        Button pick=buttonSecondary("📂  Выбрать HTML-файл");root.addView(pick);pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/html");startActivityForResult(i,PICK_HTML);});
        fileName=text("Файл не выбран",12,0xff9eb1d1,false);root.addView(fileName);
        section("04  ПРЕДПРОСМОТР");
        LinearLayout previewCard=card();preview=new WebView(this);preview.setBackgroundColor(Color.WHITE);preview.setWebViewClient(new WebViewClient());preview.getSettings().setJavaScriptEnabled(true);previewCard.addView(preview,new LinearLayout.LayoutParams(-1,dp(330)));root.addView(previewCard);preview.loadData(defaultPreview(),"text/html","UTF-8");
        section("05  ОБЛАЧНАЯ СБОРКА");
        TextView note=text("Одна кнопка — и приложение само отправит проект на сборку, дождётся результата и сохранит APK в папку «Загрузки».",13,0xffb7c8e5,false);root.addView(note);
        buildButton=button("🚀  СОБРАТЬ APK");LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(56));bp.topMargin=dp(12);root.addView(buildButton,bp);buildButton.setOnClickListener(v->startBuild());
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(0);progress.setVisibility(View.GONE);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(7)));
        progressText=text("",12,0xff9eb1d1,false);root.addView(progressText);
        status=text("Готов к работе",13,0xff72b7ff,true);status.setPadding(0,dp(12),0,dp(4));root.addView(status);
        TextView foot=text("APK Builder AI • локальная Qwen-модель + сборка APK через GitHub Actions",10,0xff63799f,false);foot.setGravity(Gravity.CENTER);foot.setPadding(0,dp(22),0,0);root.addView(foot);
        setContentView(scroll);
        JSONObject saved=findProject(activeProjectId);if(saved!=null){appName.setText(saved.optString("name","Моё приложение"));description.setText(saved.optString("description",""));String savedHtml=saved.optString("html","");if(!savedHtml.isEmpty()){htmlContent=savedHtml;preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);fileName.setText("Сохранённый проект");}}
    }

    private String buildAiPrompt(String name,String idea){
        return "Название приложения: "+name+"\n\nТребования пользователя:\n"+idea+"\n\n"+
          "Создай полноценное мобильное веб-приложение. Продумай интерфейс и рабочую логику. "+
          "Все кнопки и формы должны работать. Для хранения пользовательских данных используй localStorage. "+
          "Интерфейс на русском языке, адаптивный дизайн для телефона. Не подключай CDN, внешние библиотеки, "+
          "серверы или сетевые API. Весь CSS и JavaScript размести внутри одного HTML-файла.";
    }
    private String extractGeneratedHtml(String raw){
        if(raw==null)return "";
        String s=raw.trim();
        if(s.startsWith("```")){
            int first=s.indexOf('\n');
            if(first>=0)s=s.substring(first+1);
            int end=s.lastIndexOf("```");
            if(end>=0)s=s.substring(0,end).trim();
        }
        String low=s.toLowerCase(Locale.ROOT);
        int start=low.indexOf("<!doctype");
        if(start<0)start=low.indexOf("<html");
        if(start>0)s=s.substring(start).trim();
        return s;
    }
    private void startAiGeneration(Button generateButton){
        String idea=description.getText().toString().trim();
        if(idea.isEmpty()){toast("Сначала опиши приложение");return;}
        String name=cleanName(appName.getText().toString());
        generateButton.setEnabled(false);
        setStatus("Подготавливаю локальную нейросеть…");
        new AsyncTask<Void,String,String>(){
            protected String doInBackground(Void... ignored){
                try{
                    if(localLlm==null)localLlm=new LocalLlm();
                    localLlm.loadFromAssets(MainActivity.this,(copied,total)->{
                        int pct=total>0?(int)Math.min(95,copied*100L/total):0;
                        publishProgress("Устанавливаю модель на устройство… "+pct+"%");
                    });
                    publishProgress("Qwen загружена. Создаю приложение офлайн…");
                    return localLlm.generate(buildAiPrompt(name,idea),1100);
                }catch(Exception e){return "AI_ERROR:"+(e.getMessage()==null?e.toString():e.getMessage());}
            }
            protected void onProgressUpdate(String... values){if(values.length>0)setStatus(values[0]);}
            protected void onPostExecute(String result){
                generateButton.setEnabled(true);
                if(result==null||result.startsWith("AI_ERROR:")){
                    String error=result==null?"Пустой ответ модели":result.substring(9);
                    setStatus("Не удалось создать приложение");
                    toast("Ошибка локального ИИ: "+error);
                    return;
                }
                String generated=extractGeneratedHtml(result);
                String lower=generated.toLowerCase(Locale.ROOT);
                if(!lower.contains("<html")||!lower.contains("</html>")){
                    setStatus("Модель вернула неполный HTML");
                    toast("Попробуй уточнить описание приложения и повторить.");
                    return;
                }
                htmlContent=generated;
                preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);
                saveActiveProject();
                fileName.setText("Создано локальной нейросетью Qwen");
                setStatus("Приложение создано на устройстве. Проверь предпросмотр.");
            }
        }.execute();
    }

    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(5),0,dp(5));return t;}
    private void section(String s){TextView t=text(s,13,0xff75aaff,true);t.setPadding(0,dp(20),0,dp(9));root.addView(t);}
    private LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(8),dp(8),dp(8),dp(8));c.setBackgroundColor(Color.WHITE);return c;}
    private EditText edit(String hint,String value){EditText e=new EditText(this);e.setText(value);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(0xff7185a7);e.setTextSize(15);e.setPadding(dp(14),dp(10),dp(14),dp(10));e.setBackgroundTintList(ColorStateList.valueOf(0xff3976d8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);e.setLayoutParams(p);return e;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(15);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(ColorStateList.valueOf(0xff1769e8));return b;}
    private Button buttonSecondary(String s){Button b=button(s);b.setBackgroundTintList(ColorStateList.valueOf(0xff243b61));return b;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void setStatus(String s){if(status!=null)status.setText(s);}
    private String cleanName(String s){s=s==null?"":s.trim();return s.isEmpty()?"Моё приложение":s.replace("<","").replace(">","");}
    private String makePackageId(String name,String id){
        String slug=(name==null?"app":name.toLowerCase(Locale.ROOT)).replaceAll("[^a-z0-9]+","").replaceAll("^[0-9]+","");
        if(slug.isEmpty())slug="app";if(slug.length()>16)slug=slug.substring(0,16);
        String suffix=(id==null?UUID.randomUUID().toString():id).replace("-","");
        if(suffix.length()>7)suffix=suffix.substring(0,7);
        return "com.roman.apps."+slug+".p"+suffix;
    }
    private void editHtmlDialog(){
        EditText code=new EditText(this);code.setText(htmlContent);code.setTextColor(Color.WHITE);code.setGravity(Gravity.TOP|Gravity.START);code.setMinLines(14);code.setTextSize(12);code.setTypeface(Typeface.MONOSPACE);code.setPadding(dp(12),dp(10),dp(12),dp(10));code.setBackgroundColor(0xff142746);
        ScrollView box=new ScrollView(this);box.addView(code);
        new AlertDialog.Builder(this).setTitle("Редактор HTML").setView(box).setPositiveButton("Сохранить",(d,w)->{htmlContent=code.getText().toString();if(preview!=null)preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);saveActiveProject();setStatus("Изменения сохранены. Можно пересобрать APK.");}).setNegativeButton("Отмена",null).show();
    }
    private String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    private String defaultPreview(){return "<html><body style='font-family:sans-serif;padding:24px;color:#667'><h2>Предпросмотр</h2><p>Создай приложение по описанию или импортируй HTML.</p></body></html>";}
    private String makeHtml(String name,String prompt){
        String p=esc(prompt),n=esc(name),lower=prompt.toLowerCase(Locale.ROOT),body;
        String common="<meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><style>*{box-sizing:border-box}body{margin:0;background:#eef3fb;font-family:Arial,sans-serif;color:#14213d;padding:18px}.head{background:linear-gradient(135deg,#155eef,#6a8cff);color:white;padding:22px;border-radius:20px;margin-bottom:16px}h1{margin:0 0 7px;font-size:25px}.muted{color:#dbe7ff;font-size:12px}.card{background:white;padding:17px;border-radius:17px;box-shadow:0 5px 22px #172b4d12;margin:12px 0}input,textarea,select{width:100%;padding:13px;margin:6px 0;border:1px solid #ccd5e4;border-radius:11px;font-size:16px}textarea{min-height:130px}button{background:#155eef;color:white;border:0;border-radius:11px;padding:12px 17px;font-size:15px;margin:4px 2px}li{padding:11px 5px;border-bottom:1px solid #edf1f7;list-style:none}.row{display:flex;gap:8px}.row>*{flex:1}.pill{display:inline-block;background:#e8f0ff;color:#155eef;padding:7px 10px;border-radius:20px;font-size:12px}</style>";
        if(lower.contains("календар")||lower.contains("расписан")){
            body="<div class='card'><div class='row'><button onclick='move(-1)'>‹</button><h2 id='month'></h2><button onclick='move(1)'>›</button></div><div id='cal' style='display:grid;grid-template-columns:repeat(7,1fr);gap:5px;text-align:center'></div></div><div class='card'><h3>Добавить событие</h3><input id='eventDate' type='date'><input id='eventText' placeholder='Название события'><button onclick='addEvent()'>Сохранить</button><ul id='events'></ul></div><script>let now=new Date(),events=JSON.parse(localStorage.events||'[]');function draw(){let y=now.getFullYear(),m=now.getMonth();document.getElementById('month').textContent=now.toLocaleDateString('ru-RU',{month:'long',year:'numeric'});let c=document.getElementById('cal');c.innerHTML='';['Пн','Вт','Ср','Чт','Пт','Сб','Вс'].forEach(x=>c.innerHTML+='<b>'+x+'</b>');let first=(new Date(y,m,1).getDay()+6)%7;for(let i=0;i<first;i++)c.innerHTML+='<span></span>';for(let d=1;d<=new Date(y,m+1,0).getDate();d++)c.innerHTML+='<button style=padding:9px onclick=pickDate('+y+','+m+','+d+')>'+d+'</button>';document.getElementById('events').innerHTML=events.map(e=>'<li><b>'+e.date+'</b> — '+e.text+'</li>').join('')}function pickDate(y,m,d){eventDate.value=y+'-'+String(m+1).padStart(2,'0')+'-'+String(d).padStart(2,'0')}function move(v){now.setMonth(now.getMonth()+v);draw()}function addEvent(){if(!eventDate.value||!eventText.value.trim())return;events.push({date:eventDate.value,text:eventText.value});localStorage.events=JSON.stringify(events);eventText.value='';draw()}draw();</script>";
        }else if(lower.contains("покуп")||lower.contains("магазин")||lower.contains("продукт")){
            body="<div class='card'><h3>Список покупок</h3><form id='f' class='row'><input id='item' placeholder='Что купить?' required><button>＋</button></form><ul id='list'></ul><p class='pill' id='count'>0 покупок</p><button onclick='delete localStorage.shopping;items=[];draw()'>Очистить список</button></div><script>let items=JSON.parse(localStorage.shopping||'[]');function draw(){list.innerHTML='';items.forEach((v,i)=>{let li=document.createElement('li'),c=document.createElement('input');c.type='checkbox';c.style.width='auto';c.checked=v.done;c.onchange=()=>{items[i].done=c.checked;save()};li.append(c,document.createTextNode(' '+v.text));list.append(li)});count.textContent=items.length+' покупок'}function save(){localStorage.shopping=JSON.stringify(items);draw()}f.onsubmit=e=>{e.preventDefault();items.push({text:item.value,done:false});item.value='';save()};draw();</script>";
        }else if(lower.contains("привыч")||lower.contains("трекер")){
            body="<div class='card'><h3>Мои привычки</h3><form id='f' class='row'><input id='habit' placeholder='Новая привычка' required><button>Добавить</button></form><ul id='list'></ul></div><script>let a=JSON.parse(localStorage.habits||'[]');function draw(){list.innerHTML='';a.forEach((x,i)=>{let li=document.createElement('li'),c=document.createElement('input');c.type='checkbox';c.style.width='auto';c.checked=x.done;c.onchange=()=>{a[i].done=c.checked;save()};li.append(c,document.createTextNode(' '+x.name));list.append(li)});}function save(){localStorage.habits=JSON.stringify(a);draw()}f.onsubmit=e=>{e.preventDefault();a.push({name:habit.value,done:false});habit.value='';save()};draw();</script>";
        }else if(lower.contains("замет")||lower.contains("дневник")||lower.contains("текст")){
            body="<div class='card'><h3>Мои заметки</h3><textarea id='note' placeholder='Пиши здесь...'></textarea><button onclick='localStorage.myNote=note.value;saved.textContent=\'Сохранено на устройстве\''>Сохранить</button><p id='saved' class='pill'></p></div><script>note.value=localStorage.myNote||'';</script>";
        }else if(lower.contains("калькулятор")||lower.contains("считать")||lower.contains("расч")){
            body="<div class='card'><h3>Калькулятор</h3><input id='a' type='number' placeholder='Первое число'><select id='op'><option value='+'>＋ Сложение</option><option value='-'>− Вычитание</option><option value='*'>× Умножение</option><option value='/'>÷ Деление</option></select><input id='b' type='number' placeholder='Второе число'><button onclick='calc()'>Посчитать</button><h2 id='out'>Результат</h2></div><script>function calc(){let x=+a.value,y=+b.value,r=op.value==='+'?x+y:op.value==='-'?x-y:op.value==='*'?x*y:y===0?'На ноль делить нельзя':x/y;out.textContent=r}</script>";
        }else{
            body="<div class='card'><h3>Начнём работу</h3><p>Это стартовый экран твоего приложения. Добавь элементы и настрой его под свою задачу.</p><input id='entry' placeholder='Напиши что-нибудь'><button onclick='result.textContent=entry.value||\'Кнопка работает!\''>Добавить</button><p id='result'></p></div>";
        }
        return "<!doctype html><html lang='ru'>"+common+"<title>"+n+"</title><body><header class='head'><h1>"+n+"</h1><span class='muted'>Создано в APK Builder AI</span></header><p>"+p+"</p>"+body+"</body></html>";
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(requestCode==PICK_HTML){try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int x;while((x=in.read(b))>0)out.write(b,0,x);htmlContent=out.toString("UTF-8");fileName.setText("Импортировано: "+queryName(uri));preview.loadDataWithBaseURL(null,htmlContent,"text/html","UTF-8",null);saveActiveProject();setStatus("HTML загружен. Можно собирать APK.");}catch(Exception e){toast("Ошибка чтения: "+e.getMessage());}}
        else if(requestCode==PICK_ICON){try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap original=BitmapFactory.decodeStream(in);if(original==null)throw new IOException("Не удалось открыть изображение");int side=Math.min(original.getWidth(),original.getHeight());Bitmap square=Bitmap.createBitmap(original,(original.getWidth()-side)/2,(original.getHeight()-side)/2,side,side);Bitmap scaled=Bitmap.createScaledBitmap(square,512,512,true);ByteArrayOutputStream out=new ByteArrayOutputStream();scaled.compress(Bitmap.CompressFormat.PNG,100,out);JSONObject p=findProject(activeProjectId);if(p!=null){p.put("icon",Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP));JSONArray all=projects();for(int i=0;i<all.length();i++)if(activeProjectId.equals(all.optJSONObject(i).optString("id"))){all.put(i,p);break;}saveProjects(all);}toast("Иконка сохранена для этого проекта");buildUi();}catch(Exception e){toast("Не удалось сохранить иконку: "+e.getMessage());}}
    }
    private String queryName(Uri u){try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception ignored){}return "index.html";}

    private void saveToken(String value)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(KEY_ALIAS)){
            KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            kg.generateKey();
        }
        SecretKey key=((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS,null)).getSecretKey();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key);
        byte[] encrypted=c.doFinal(value.getBytes("UTF-8"));
        getSharedPreferences(PREF,0).edit().putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("token",Base64.encodeToString(encrypted,Base64.NO_WRAP)).apply();
    }
    private void saveRefreshToken(String value)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        SecretKey key=((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS,null)).getSecretKey();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key);
        byte[] encrypted=c.doFinal(value.getBytes("UTF-8"));
        getSharedPreferences(PREF,0).edit().putString("refresh_iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("refresh_token",Base64.encodeToString(encrypted,Base64.NO_WRAP)).apply();
    }
    private String readRefreshToken()throws Exception{
        android.content.SharedPreferences p=getSharedPreferences(PREF,0);
        String iv=p.getString("refresh_iv",null),data=p.getString("refresh_token",null);if(iv==null||data==null)return null;
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        SecretKey key=((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS,null)).getSecretKey();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(data,Base64.NO_WRAP)),"UTF-8");
    }
    private String readToken()throws Exception{
        android.content.SharedPreferences p=getSharedPreferences(PREF,0);
        String iv=p.getString("iv",null),data=p.getString("token",null);if(iv==null||data==null)return null;
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        SecretKey key=((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS,null)).getSecretKey();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));
        String token=new String(c.doFinal(Base64.decode(data,Base64.NO_WRAP)),"UTF-8");
        long expiry=p.getLong("expires_at",0);
        if(expiry>0&&System.currentTimeMillis()>expiry-120000){
            String refresh=readRefreshToken();if(refresh==null)return null;
            String form="client_id="+URLEncoder.encode(GITHUB_CLIENT_ID,"UTF-8")+"&grant_type=refresh_token&refresh_token="+URLEncoder.encode(refresh,"UTF-8");
            JSONObject renewed=oauthPost("https://github.com/login/oauth/access_token",form);
            token=renewed.getString("access_token");saveToken(token);
            if(renewed.has("refresh_token"))saveRefreshToken(renewed.getString("refresh_token"));
            long seconds=renewed.optLong("expires_in",0);
            if(seconds>0)p.edit().putLong("expires_at",System.currentTimeMillis()+seconds*1000L).apply();else p.edit().remove("expires_at").apply();
        }
        return token;
    }
    private void showAccountDialog(){
        String user=getSharedPreferences(PREF,0).getString("github_user",null);
        String repo=getSharedPreferences(PREF,0).getString("github_repo",null);
        if(user!=null){
            new AlertDialog.Builder(this).setTitle("GitHub подключён")
              .setMessage("Аккаунт: "+user+"\nРепозиторий проектов: "+(repo==null?REPO_NAME:repo)+"\n\nПроекты будут храниться в приватном репозитории.")
              .setPositiveButton("Выйти",(d,w)->{getSharedPreferences(PREF,0).edit().clear().apply();try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(KEY_ALIAS);}catch(Exception ignored){}activeProjectId="";htmlContent="";toast("Вы вышли из GitHub");showHome();})
              .setNegativeButton("Закрыть",null).show();
        }else startGitHubLogin();
    }
    private void startGitHubLogin(){
        if(GITHUB_CLIENT_ID.startsWith("YOUR_")){new AlertDialog.Builder(this).setTitle("Нужна настройка GitHub OAuth")
          .setMessage("Сначала нужно зарегистрировать OAuth App в GitHub и добавить его Client ID в APK Builder AI. Client ID — открытый идентификатор приложения; пароль и секретный ключ GitHub вводить сюда не нужно.")
          .setPositiveButton("Понятно",null).show();return;}
        new AsyncTask<Void,String,String>(){
          protected void onPreExecute(){setStatus("Подключаю вход GitHub…");}
          protected String doInBackground(Void...v){try{
            JSONObject d=oauthPost("https://github.com/login/device/code","client_id="+URLEncoder.encode(GITHUB_CLIENT_ID,"UTF-8")+"&scope="+URLEncoder.encode("repo workflow","UTF-8"));
            String device=d.getString("device_code"),code=d.getString("user_code"),url=d.optString("verification_uri","https://github.com/login/device");
            runOnUiThread(()->new AlertDialog.Builder(MainActivity.this).setTitle("Вход через GitHub")
              .setMessage("Код подтверждения:\n\n"+code+"\n\nОткроется официальный сайт GitHub. Введи этот код там и подтверди доступ APK Builder AI.")
              .setPositiveButton("Открыть GitHub",(a,b)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast(url);}})
              .setNegativeButton("Позже",null).show());
            int interval=d.optInt("interval",5);long expires=System.currentTimeMillis()+d.optInt("expires_in",900)*1000L;
            while(System.currentTimeMillis()<expires){
              Thread.sleep(interval*1000L);
              JSONObject t=oauthPost("https://github.com/login/oauth/access_token","client_id="+URLEncoder.encode(GITHUB_CLIENT_ID,"UTF-8")+"&device_code="+URLEncoder.encode(device,"UTF-8")+"&grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code");
              if(t.has("access_token")){
                String token=t.getString("access_token");saveToken(token);if(t.has("refresh_token"))saveRefreshToken(t.getString("refresh_token"));long tokenSeconds=t.optLong("expires_in",0);if(tokenSeconds>0)getSharedPreferences(PREF,0).edit().putLong("expires_at",System.currentTimeMillis()+tokenSeconds*1000L).apply();
                JSONObject me=api("GET","/user",token,null);String login=me.getString("login");
                JSONObject body=new JSONObject();body.put("name",REPO_NAME);body.put("private",true);body.put("auto_init",true);
                try{api("POST","/user/repos",token,body);}catch(Exception already){api("GET","/repos/"+login+"/"+REPO_NAME,token,null);}
                getSharedPreferences(PREF,0).edit().putString("github_user",login).putString("github_repo",login+"/"+REPO_NAME).apply();
                ensureWorkflow(token,login+"/"+REPO_NAME);
                return "OK:"+login;
              }
              String error=t.optString("error");
              if("authorization_pending".equals(error))continue;
              if("slow_down".equals(error)){interval+=5;continue;}
              if("expired_token".equals(error))return "Срок действия кода истёк. Попробуй войти снова.";
              if("access_denied".equals(error))return "Вход отменён в GitHub.";
              return "Ошибка OAuth: "+error;
            }
            return "Срок действия кода истёк. Попробуй войти снова.";
          }catch(Exception e){return "Не удалось войти: "+e.getMessage();}}
          protected void onPostExecute(String result){if(result.startsWith("OK:")){setStatus("GitHub подключён: "+result.substring(3));toast("GitHub подключён. Приватный репозиторий готов.");showHome();}else{setStatus(result);toast(result);}}
        }.execute();
    }
    private JSONObject oauthPost(String endpoint,String form)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();c.setRequestMethod("POST");c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setDoOutput(true);
        c.setRequestProperty("Accept","application/json");c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=utf-8");
        try(OutputStream o=c.getOutputStream()){o.write(form.getBytes("UTF-8"));}
        int code=c.getResponseCode();String response=readAll(code>=200&&code<300?c.getInputStream():c.getErrorStream());c.disconnect();
        if(code<200||code>=300)throw new IOException("OAuth HTTP "+code+": "+response);return new JSONObject(response);
    }
    private void ensureWorkflow(String token,String repo)throws Exception{
        String workflow="name: Build generated Android APK\non:\n  push:\n    branches: [ main, master ]\n    paths:\n      - 'build-input/project.zip'\n      - '.github/workflows/build-apk.yml'\n  workflow_dispatch:\npermissions:\n  contents: read\n  actions: read\njobs:\n  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n      - uses: actions/setup-java@v4\n        with:\n          distribution: temurin\n          java-version: '17'\n      - uses: android-actions/setup-android@v3\n        with:\n          packages: 'platform-tools platforms;android-35 build-tools;35.0.0'\n      - uses: gradle/actions/setup-gradle@v4\n        with:\n          gradle-version: '8.9'\n      - name: Extract project\n        run: |\n          mkdir -p user-project\n          unzip -q build-input/project.zip -d user-project\n          test -f user-project/settings.gradle\n      - name: Build APK\n        working-directory: user-project\n        run: gradle assembleDebug\n      - uses: actions/upload-artifact@v4\n        with:\n          name: generated-android-apk\n          path: user-project/app/build/outputs/apk/debug/*.apk\n          if-no-files-found: error\n";
        String path="/repos/"+repo+"/contents/.github/workflows/build-apk.yml";JSONObject old=null;
        try{old=api("GET",path,token,null);}catch(Exception ignored){}
        JSONObject body=new JSONObject();body.put("message","APK Builder AI: configure private cloud build");body.put("content",Base64.encodeToString(workflow.getBytes("UTF-8"),Base64.NO_WRAP));body.put("branch","main");if(old!=null)body.put("sha",old.getString("sha"));
        api("PUT",path,token,body);
    }
    private void reportProgress(String message,int percent){runOnUiThread(()->{progressText.setText(message);progress.setProgress(percent);});}
    private void startBuild(){
        if(htmlContent==null||htmlContent.trim().isEmpty()){toast("Сначала создай приложение или импортируй HTML");return;}
        try{if(readToken()==null){startGitHubLogin();return;}}catch(Exception e){startGitHubLogin();return;}
        saveActiveProject();buildHtml=htmlContent;buildAppName=cleanName(appName.getText().toString());JSONObject active=findProject(activeProjectId);buildPackageId=makePackageId(buildAppName,activeProjectId);buildIconBase64=active==null?"":active.optString("icon","");
        buildButton.setEnabled(false);progress.setVisibility(View.VISIBLE);progress.setProgress(5);progressText.setText("Подготавливаю Android-проект…");setStatus("Подключаюсь к облачной сборке…");
        Intent keepAlive = new Intent(this, BuildKeepAliveService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(keepAlive);
        else startService(keepAlive);
        new BuildTask().execute();
    }
    private class BuildTask extends AsyncTask<Void,String,BuildResult>{
        protected BuildResult doInBackground(Void...v){try{return buildCloud();}catch(Exception e){return new BuildResult(null,e.getMessage());}}
        protected void onProgressUpdate(String...s){progressText.setText(s[0]);if(s.length>1)progress.setProgress(Integer.parseInt(s[1]));}
        protected void onPostExecute(BuildResult r){stopService(new Intent(MainActivity.this,BuildKeepAliveService.class));buildButton.setEnabled(true);if(r.error!=null){setStatus("Ошибка сборки");progressText.setText(r.error);toast("Сборка не завершилась. Подробности ниже.");}else{progress.setProgress(100);progressText.setText("APK сохранён: "+r.path);setStatus("Готово! APK находится в папке «Загрузки».");try{JSONObject p=findProject(activeProjectId);if(p!=null){p.put("status","APK собран");p.put("html",buildHtml);p.put("name",buildAppName);p.put("packageId",buildPackageId);JSONArray a=projects();for(int i=0;i<a.length();i++)if(activeProjectId.equals(a.optJSONObject(i).optString("id"))){a.put(i,p);break;}saveProjects(a);}}catch(Exception ignored){}toast("APK успешно собран и сохранён в Загрузки");}}
    }
    private static class BuildResult{String path,error;BuildResult(String p,String e){path=p;error=e;}}
    private JSONObject api(String method,String endpoint,String token,JSONObject body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com"+endpoint).openConnection();c.setRequestMethod(method);c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes("UTF-8"));}}
        int code=c.getResponseCode();InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();String response=readAll(in);c.disconnect();if(code<200||code>=300)throw new IOException("GitHub API "+code+": "+response);return response.isEmpty()?new JSONObject():new JSONObject(response);
    }
    private String readAll(InputStream in)throws Exception{if(in==null)return "";try(BufferedReader r=new BufferedReader(new InputStreamReader(in,"UTF-8"))){StringBuilder b=new StringBuilder();String line;while((line=r.readLine())!=null)b.append(line);return b.toString();}}
    private BuildResult buildCloud()throws Exception{
        String token=readToken();String repo=getSharedPreferences(PREF,0).getString("github_repo",null);if(repo==null)throw new IOException("Сначала подключи GitHub.");byte[] projectZip=makeProjectZip();
        reportProgress("Отправляю проект в GitHub…",12);
        String path="/repos/"+repo+"/contents/build-input/project.zip";
        JSONObject old=null;try{old=api("GET",path,token,null);}catch(Exception ignored){}
        JSONObject put=new JSONObject();put.put("message","APK Builder AI: upload project for cloud build");put.put("content",Base64.encodeToString(projectZip,Base64.NO_WRAP));put.put("branch","main");if(old!=null&&old.has("sha"))put.put("sha",old.getString("sha"));
        JSONObject saved=api("PUT",path,token,put);String commit=saved.getJSONObject("commit").getString("sha");
        reportProgress("Проект отправлен. Запускаю сборку…",22);
        long start=System.currentTimeMillis();JSONObject run=null;
        while(System.currentTimeMillis()-start<180000){
            JSONObject runs=api("GET","/repos/"+repo+"/actions/runs?branch=main&event=push&per_page=10",token,null);JSONArray arr=runs.getJSONArray("workflow_runs");
            for(int i=0;i<arr.length();i++){JSONObject candidate=arr.getJSONObject(i);if(commit.equals(candidate.optString("head_sha"))){run=candidate;break;}}
            if(run!=null&&"completed".equals(run.optString("status")))break;
            Thread.sleep(3000);reportProgress("Облачная сборка выполняется…",45);
        }
        if(run==null)throw new IOException("Не удалось найти запуск сборки за 3 минуты.");if(!"completed".equals(run.optString("status")))throw new IOException("Сборка ещё выполняется. Попробуй проверить позже.");if(!"success".equals(run.optString("conclusion")))throw new IOException("GitHub Actions завершил сборку с ошибкой. Проверь проект и повтори.");
        reportProgress("Сборка готова. Получаю APK…",75);
        JSONObject arts=api("GET","/repos/"+repo+"/actions/runs/"+run.getLong("id")+"/artifacts",token,null);JSONArray artifacts=arts.getJSONArray("artifacts");String download=null;
        for(int i=0;i<artifacts.length();i++){JSONObject a=artifacts.getJSONObject(i);if("generated-android-apk".equals(a.optString("name"))&&!a.optBoolean("expired")){download=a.getString("archive_download_url");break;}}
        if(download==null)throw new IOException("Артефакт APK не найден в результате сборки.");
        reportProgress("Скачиваю APK на устройство…",88);
        byte[] zip=downloadArtifact(download,token);String savedPath=extractAndSaveApk(zip);
        return new BuildResult(savedPath,null);
    }
    private byte[] makeProjectZip()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();ZipOutputStream z=new ZipOutputStream(bytes);String pkg=buildPackageId;String label=xml(buildAppName);
        add(z,"settings.gradle","pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\nrootProject.name='GeneratedApp'\ninclude ':app'\n");
        add(z,"build.gradle","plugins { id 'com.android.application' version '8.7.3' apply false }\n");
        add(z,"gradle.properties","org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n");
        add(z,"app/build.gradle","plugins { id 'com.android.application' }\nandroid {\n    namespace '"+pkg+"'\n    compileSdk 35\n    defaultConfig {\n        applicationId '"+pkg+"'\n        minSdk 23\n        targetSdk 28\n        versionCode 1\n        versionName '1.0'\n    }\n}\n");
        add(z,"app/src/main/AndroidManifest.xml","<manifest xmlns:android='http://schemas.android.com/apk/res/android'><application android:label='"+label+"' android:icon='@mipmap/ic_launcher' android:theme='@android:style/Theme.Material.Light.NoActionBar'><activity android:name='.MainActivity' android:exported='true'><intent-filter><action android:name='android.intent.action.MAIN'/><category android:name='android.intent.category.LAUNCHER'/></intent-filter></activity></application></manifest>\n");
        add(z,"app/src/main/java/"+pkg.replace('.','/')+"/MainActivity.java","package "+pkg+";\nimport android.app.*;import android.os.*;import android.webkit.*;\npublic class MainActivity extends Activity { public void onCreate(Bundle b){super.onCreate(b); WebView w=new WebView(this); w.getSettings().setJavaScriptEnabled(true); w.getSettings().setDomStorageEnabled(true); setContentView(w); w.loadUrl(\"file:///android_asset/index.html\");} }\n");
        if(buildIconBase64!=null&&!buildIconBase64.isEmpty()){byte[] icon=Base64.decode(buildIconBase64,Base64.DEFAULT);z.putNextEntry(new ZipEntry("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"));z.write(icon);z.closeEntry();}else add(z,"app/src/main/res/mipmap-anydpi/ic_launcher.xml","<vector xmlns:android='http://schemas.android.com/apk/res/android' android:width='108dp' android:height='108dp' android:viewportWidth='108' android:viewportHeight='108'><path android:fillColor='#10264A' android:pathData='M0,0h108v108h-108z'/><path android:fillColor='#42C7FF' android:pathData='M20,22h68v64h-68z'/><path android:fillColor='#FFFFFF' android:pathData='M35,43a7,7 0,1 1,14 0a7,7 0,1 1,-14 0 M59,43a7,7 0,1 1,14 0a7,7 0,1 1,-14 0 M35,61h38v17h-38z'/></vector>");add(z,"app/src/main/assets/index.html",buildHtml);add(z,"README.md","# "+label+"\n\nGenerated by APK Builder AI.\n");z.close();return bytes.toByteArray();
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