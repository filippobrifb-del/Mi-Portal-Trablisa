package com.fbsolutions.miportal;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import android.widget.*;
import android.text.InputType;
import android.security.keystore.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import android.util.Base64;
import org.json.*;
import java.math.BigInteger;

public class MainActivity extends Activity {
 static final String URL="https://trablisa.portaldelempleado.es/";
 JSONObject accounts=new JSONObject(), emails=new JSONObject(), labels=new JSONObject(); String pending; boolean recoveryMode=false, expiryPrompted=false; boolean resetSubmitted=false, resetAuthorized=false; int verification=0; boolean emailSent=false; String selected; WebView web; AlertDialog documentPopup; byte[] exportPdf;
 javax.crypto.SecretKey key() throws Exception {
 KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
 if(!ks.containsAlias("portal")){KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder("portal",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());g.generateKey();}
 return (javax.crypto.SecretKey)ks.getKey("portal",null);
 }
 void save() throws Exception {storeVault(true);}
 void storeVault(boolean sync) throws Exception {Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());String v=Base64.encodeToString(c.getIV(),2)+":"+Base64.encodeToString(c.doFinal(new JSONObject().put("accounts",accounts).put("emails",emails).put("labels",labels).toString().getBytes("UTF-8")),2);if(!getPreferences(0).edit().putString("vault",v).putString("dirty","pending").commit())throw new Exception("save");if(sync)queueCopy();}
 void load() throws Exception {String v=getPreferences(0).getString("vault","");if(v.isEmpty())return;String[] p=v.split(":");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],2)));JSONObject data=new JSONObject(new String(c.doFinal(Base64.decode(p[1],2)),"UTF-8")); if(data.optJSONObject("accounts")!=null){accounts=data.getJSONObject("accounts");emails=data.optJSONObject("emails");if(emails==null)emails=new JSONObject();labels=data.optJSONObject("labels");if(labels==null)labels=new JSONObject();}else accounts=data;}
 void msg(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);try{load();unlock();}catch(Exception e){msg("No se pueden abrir las credenciales");finish();}}
 void unlock(){android.app.KeyguardManager k=(android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE);if(k.isDeviceSecure()){Intent i=k.createConfirmDeviceCredentialIntent("Mi Portal Trablisa","Confirma tu identidad");if(i!=null){startActivityForResult(i,42);return;}}msg("Configura un bloqueo de pantalla para proteger tus credenciales");finish();}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT||request==IMPORT){
 if(result==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme())){
 android.net.Uri file=data.getData();
 if(request==EXPORT)finishKey(true,file);else restoreOptions(file);
 }return;}if(request==724){savePdfResult(result,data);return;}if(request==42){if(result==RESULT_OK){home();if(prefs().contains("dirty"))queueCopy();handleIncoming(getIntent());}else finish();}}
 void handleIncoming(Intent i){if(i==null)return;String url=null;if(Intent.ACTION_VIEW.equals(i.getAction()))url=i.getDataString();else if(Intent.ACTION_SEND.equals(i.getAction())){String s=i.getStringExtra(Intent.EXTRA_TEXT);if(s!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("https://[^\\s<>\"']+").matcher(s);while(m.find()){if(trusted(m.group())){url=m.group();break;}}}}if(url==null||!trusted(url))return;final String link=url;choose(n->{new AlertDialog.Builder(this).setTitle("Abrir recuperación").setMessage("Confirma el usuario y el enlace de recuperación antes de continuar.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,j)->{if(!n.equals(selected)||pending==null) {selected=n;pending=nextPassword();} recoveryMode=false;resetSubmitted=false;resetAuthorized=true;verification=0;portal(link);}).show();});}
 boolean night=false;
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
 android.graphics.drawable.GradientDrawable bg(int a,int b,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
 TextView heading(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setGravity(17);return t;}
 LinearLayout panel(){night=getPreferences(0).getBoolean("night",false);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(16),dp(68),dp(16),dp(16));l.setBackground(bg(night?0xff101b30:0xffeaf3ff,night?0xff192c45:0xfff8fbff,0));return l;}
 void button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->r.run());l.addView(b);}
 String[] names(){java.util.ArrayList<String> a=new java.util.ArrayList<>();accounts.keys().forEachRemaining(a::add);return a.toArray(new String[0]);}
 void choose(java.util.function.Consumer<String> action){String[] a=names();if(a.length==0){edit(null);return;}new AlertDialog.Builder(this).setTitle("Seleccionar usuario").setItems(java.util.Arrays.stream(a).map(n->labels.optString(n,n)).toArray(String[]::new),(d,i)->action.accept(a[i])).show();}
 LinearLayout compactRow(LinearLayout parent){LinearLayout r=new LinearLayout(this);r.setOrientation(0);r.setBaselineAligned(false);r.setGravity(android.view.Gravity.CENTER_VERTICAL);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
 void small(LinearLayout r,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(12);b.setGravity(android.view.Gravity.CENTER);b.setIncludeFontPadding(false);b.setMaxLines(2);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setTextColor(0xffffffff);b.setBackground(bg(0xff174a80,0xff2474ae,12));b.setPadding(4,0,4,0);b.setMinHeight(0);b.setMinimumHeight(0);b.setOnClickListener(v->action.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(3),dp(4),dp(3),dp(4));r.addView(b,lp);}
 void space(LinearLayout l){l.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,(int)(40*getResources().getDisplayMetrics().density)));}
 void home(){LinearLayout l=panel();LinearLayout top=compactRow(l);small(top,"Copias · Drive",this::copies);small(top,night?"☀ Día":"☾ Noche",()->{getPreferences(0).edit().putBoolean("night",!night).putString("dirty","pending").apply();queueCopy();home();});TextView t=heading("TRABLISA",34,0xffffffff);t.setTypeface(null,1);t.setBackground(bg(0xff082b50,0xff17649b,18));t.setPadding(0,dp(24),0,dp(24));l.addView(t);l.addView(heading("Portal del empleado",24,night?0xffffffff:0xff12365b));space(l);LinearLayout r=compactRow(l);small(r,"Acceder al portal",()->choose(n->{selected=n;pending=null;verification=0;resetSubmitted=false;resetAuthorized=false;expiryPrompted=false;recoveryMode=false;portal();}));small(r,"Añadir usuario",()->edit(null));LinearLayout r2=compactRow(l);small(r2,"Editar usuario",()->choose(this::edit));small(r2,"Eliminar usuario",()->choose(n->new AlertDialog.Builder(this).setMessage("¿Eliminar "+n+"?").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,i)->{try{accounts.remove(n);emails.remove(n);labels.remove(n);save();}catch(Exception e){msg("Error al guardar");}}).show()));l.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,0,1));l.addView(heading("FB  SOLUTIONS",20,night?0xffa8d5ff:0xff174a80));l.addView(heading("Versión 2.4 · Aplicación independiente",12,night?0xffb5c8df:0xff526780));setContentView(l);}
 void edit(String n){LinearLayout l=panel();EditText name=new EditText(this),u=new EditText(this),p=new EditText(this),mail=new EditText(this);for(EditText field:new EditText[]{name,u,p,mail}){field.setTextColor(night?0xffffffff:0xff12365b);field.setHintTextColor(night?0xffb5c8df:0xff526780);}name.setHint("Nombre");if(n!=null)name.setText(labels.optString(n,n));l.addView(name);u.setHint("Usuario");p.setHint("Contraseña");p.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);p.setTransformationMethod(null);if(n!=null){u.setText(n);p.setText(accounts.optString(n));}l.addView(u);l.addView(p);mail.setHint("Correo electrónico de recuperación");mail.setInputType(33);if(n!=null)mail.setText(emails.optString(n));l.addView(mail);new AlertDialog.Builder(this).setTitle("Credenciales").setView(l).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,i)->{try{String s=u.getText().toString().trim();if(s.isEmpty()||p.length()==0){msg("Campos obligatorios");return;}String address=mail.getText().toString().trim();if(!address.isEmpty()&&!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){msg("Correo no válido");return;}if(n!=null&&!n.equals(s)){accounts.remove(n);if(emails.has(n)){emails.put(s,emails.optString(n));emails.remove(n);}}if(n!=null&&!n.equals(s))labels.remove(n);labels.put(s,name.getText().toString().trim().isEmpty()?s:name.getText().toString().trim());accounts.put(s,p.getText().toString());if(address.isEmpty())emails.remove(s);else emails.put(s,address);save();}catch(Exception e){msg("Error al guardar");}}).show();}
 boolean trusted(String s){android.net.Uri u=android.net.Uri.parse(s);return "https".equals(u.getScheme())&&"trablisa.portaldelempleado.es".equalsIgnoreCase(u.getHost())&& (u.getPort()==-1||u.getPort()==443);}
 void email(String n){EditText e=new EditText(this);e.setInputType(33);e.setText(emails.optString(n));new AlertDialog.Builder(this).setTitle("Correo de recuperación").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,i)->{String v=e.getText().toString().trim();if(!android.util.Patterns.EMAIL_ADDRESS.matcher(v).matches()){msg("Correo no válido");return;}try{emails.put(n,v);save();if(recoveryMode&&web!=null&&n.equals(selected))fillRecoveryEmail();}catch(Exception ex){msg("Error al guardar");}}).show();}
 void portal(){portal(URL);} void portal(String initialUrl){LinearLayout l=panel();l.setPadding(dp(16),dp(44),dp(16),dp(16));LinearLayout r=compactRow(l);small(r,"Rellenar credenciales",()->fill());small(r,"Cambiar contraseña",()->changePassword());small(r,"Volver",()->backPage());LinearLayout r2=compactRow(l);small(r2,"Pegar enlace de recuperación",()->resetLink());small(r2,"Confirmar cambio",()->renew());for(int i=0;i<l.getChildCount();i++){if(l.getChildAt(i) instanceof LinearLayout){LinearLayout row=(LinearLayout)l.getChildAt(i);for(int j=0;j<row.getChildCount();j++){android.view.View child=row.getChildAt(j);if(child instanceof Button){Button b=(Button)child;b.setTextSize(11);LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)b.getLayoutParams();lp.height=dp(48);lp.setMargins(dp(3),dp(2),dp(3),dp(2));b.setLayoutParams(lp);}}}}Button expand=new Button(this);expand.setText("Pantalla completa");expand.setTextSize(11);expand.setMinHeight(0);expand.setMinimumHeight(0);l.addView(expand,new LinearLayout.LayoutParams(-1,dp(36)));web=new WebView(this);web.getSettings().setBuiltInZoomControls(true);web.getSettings().setDisplayZoomControls(false);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.setDownloadListener(this::downloadDocument);web.getSettings().setSupportMultipleWindows(true);web.getSettings().setJavaScriptCanOpenWindowsAutomatically(true);web.setWebChromeClient(new WebChromeClient(){@Override public boolean onCreateWindow(WebView view,boolean dialog,boolean gesture,Message result){if(view.getUrl()==null||!trusted(view.getUrl()))return false;WebView child=new WebView(MainActivity.this);child.getSettings().setBuiltInZoomControls(true);child.getSettings().setDisplayZoomControls(false);child.getSettings().setJavaScriptEnabled(true);child.getSettings().setDomStorageEnabled(true);child.getSettings().setAllowFileAccess(false);child.getSettings().setAllowContentAccess(false);child.setDownloadListener(MainActivity.this::downloadDocument);child.getSettings().setUserAgentString(web.getSettings().getUserAgentString());child.setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView w,String url){if(url!=null&&url.startsWith("blob:https://trablisa.portaldelempleado.es/"))readBlob(w,url);}@Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){if(!"GET".equals(r.getMethod())||!r.isForMainFrame()||!trusted(r.getUrl().toString()))return null;try{java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(r.getUrl().toString()).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);String cookie=CookieManager.getInstance().getCookie(r.getUrl().toString());if(cookie!=null)c.setRequestProperty("Cookie",cookie);for(java.util.Map.Entry<String,String> h:r.getRequestHeaders().entrySet())if(!h.getKey().equalsIgnoreCase("Cookie"))c.setRequestProperty(h.getKey(),h.getValue());String type=c.getContentType();if(c.getResponseCode()!=200||type==null||!type.toLowerCase(java.util.Locale.ROOT).contains("application/pdf")){c.disconnect();return null;}java.io.File file=java.io.File.createTempFile("document-",".pdf",getCacheDir());try(java.io.InputStream in=c.getInputStream();java.io.FileOutputStream out=new java.io.FileOutputStream(file)){byte[] b=new byte[8192];int n;long total=0;while((n=in.read(b))!=-1){total+=n;if(total>50000000)throw new java.io.IOException();out.write(b,0,n);}}finally{c.disconnect();}runOnUiThread(()->showPdf(file));return new WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream("Documento PDF".getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){return null;}}@Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){String u=r.getUrl().toString();if(u.startsWith("blob:https://trablisa.portaldelempleado.es/")){readBlob(web,u);return true;}return !"about:blank".equals(u)&&!trusted(u);}});AlertDialog popup=new AlertDialog.Builder(MainActivity.this).setTitle("Abriendo documento…").setView(child).setPositiveButton("Cancelar",null).create();documentPopup=popup;popup.setOnDismissListener(d->{child.stopLoading();child.destroy();});child.setWebChromeClient(new WebChromeClient(){@Override public void onCloseWindow(WebView w){popup.dismiss();}});popup.show();popup.getWindow().setLayout(1,1);WebView.WebViewTransport transport=(WebView.WebViewTransport)result.obj;transport.setWebView(child);result.sendToTarget();return true;}});web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return !trusted(r.getUrl().toString());}public void onPageFinished(WebView w,String url){if(trusted(url)){if(recoveryMode)web.postDelayed(()->{if(web==w)fillRecoveryEmail();},700);else if(pending!=null){if(resetSubmitted)web.postDelayed(()->{if(web==w)resetFill();},700);}else {fill();expiryCheck();}}}});android.widget.FrameLayout frame=new android.widget.FrameLayout(this);frame.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));Button restore=new Button(this);restore.setText("↙");restore.setContentDescription("Volver a vista reducida");android.widget.FrameLayout.LayoutParams floating=new android.widget.FrameLayout.LayoutParams(dp(56),dp(48),android.view.Gravity.BOTTOM|android.view.Gravity.END);floating.setMargins(0,0,dp(8),dp(8));frame.addView(restore,floating);restore.setVisibility(android.view.View.GONE);l.addView(frame,new LinearLayout.LayoutParams(-1,0,1));expand.setOnClickListener(v->{for(int i=0;i<l.getChildCount()-1;i++)l.getChildAt(i).setVisibility(android.view.View.GONE);l.setPadding(0,dp(28),0,0);restore.setVisibility(android.view.View.VISIBLE);});restore.setOnClickListener(v->{for(int i=0;i<l.getChildCount()-1;i++)l.getChildAt(i).setVisibility(android.view.View.VISIBLE);l.setPadding(dp(16),dp(44),dp(16),dp(16));restore.setVisibility(android.view.View.GONE);});setContentView(l);CookieManager.getInstance().removeAllCookies(v->{if(web!=null)web.loadUrl(initialUrl);});}
 void openBrowser(String url){if(url==null||!trusted(url))url=URL;Intent i=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url));Bundle extras=new Bundle();extras.putBinder("android.support.customtabs.extra.SESSION",null);i.putExtras(extras);i.putExtra("android.support.customtabs.extra.TITLE_VISIBILITY",1);i.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR",0xff174a80);try{startActivity(i);}catch(ActivityNotFoundException e){msg("No hay navegador disponible");}} void readBlob(WebView w,String url){if(w==null||!url.startsWith("blob:https://trablisa.portaldelempleado.es/"))return;String js="(function(){window.__pdfResult=null;fetch("+JSONObject.quote(url)+").then(r=>r.blob()).then(b=>{if(b.size>15000000)throw Error();let f=new FileReader();f.onload=()=>window.__pdfResult=f.result;f.onerror=()=>window.__pdfResult='ERROR';f.readAsDataURL(b);}).catch(()=>window.__pdfResult='ERROR');return true;})()";w.evaluateJavascript(js,v->pollBlob(w,0));} void pollBlob(WebView w,int attempt){if(attempt>40){msg("No se pudo recuperar el documento temporal");return;}w.postDelayed(()->w.evaluateJavascript("window.__pdfResult",v->{if(v==null||"null".equals(v)){pollBlob(w,attempt+1);return;}try{String data=(String)new JSONTokener(v).nextValue();if(!data.startsWith("data:"))throw new Exception();byte[] bytes=Base64.decode(data.substring(data.indexOf(',')+1),Base64.DEFAULT);if(bytes.length<5||!new String(bytes,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"))throw new Exception();java.io.File file=java.io.File.createTempFile("document-",".pdf",getCacheDir());try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){out.write(bytes);}w.evaluateJavascript("delete window.__pdfResult",null);showPdf(file);}catch(Exception e){msg("No se pudo recuperar el PDF temporal");}}),250);} class PdfZoom extends android.view.View {
   final android.graphics.pdf.PdfRenderer pdf;
   final float[] offsets;
   float zoom=1,x,y,lastX,lastY,focusX,focusY;
   final android.view.ScaleGestureDetector pinch;
   android.graphics.Bitmap buffer;
   boolean closed;
   PdfZoom(android.graphics.pdf.PdfRenderer source){
     super(MainActivity.this);pdf=source;
     offsets=new float[pdf.getPageCount()+1];
     for(int i=0;i<pdf.getPageCount();i++){
       try(android.graphics.pdf.PdfRenderer.Page page=pdf.openPage(i)){
         offsets[i+1]=offsets[i]+page.getHeight()/(float)page.getWidth()+0.012f;
       }
     }
     pinch=new android.view.ScaleGestureDetector(getContext(),new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener(){
       public boolean onScaleBegin(android.view.ScaleGestureDetector d){
         focusX=d.getFocusX();focusY=d.getFocusY();return true;
       }
       public boolean onScale(android.view.ScaleGestureDetector d){
         float next=Math.max(1f,Math.min(6f,zoom*d.getScaleFactor()));
         x=(x+focusX)*next/zoom-d.getFocusX();y=(y+focusY)*next/zoom-d.getFocusY();
         focusX=d.getFocusX();focusY=d.getFocusY();zoom=next;limit();invalidate();return true;
       }
     });
     pinch.setQuickScaleEnabled(false);
   }
   void limit(){
     x=Math.max(0,Math.min(x,getWidth()*(zoom-1)));
     y=Math.max(0,Math.min(y,getWidth()*zoom*offsets[offsets.length-1]-getHeight()));
   }
   public boolean onTouchEvent(android.view.MotionEvent e){
     if(e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN)getParent().requestDisallowInterceptTouchEvent(true);
     pinch.onTouchEvent(e);
     if(e.getActionMasked()==android.view.MotionEvent.ACTION_MOVE&&e.getPointerCount()==1){
       x+=lastX-e.getX();y+=lastY-e.getY();limit();invalidate();
     }
     int index=e.getActionMasked()==android.view.MotionEvent.ACTION_POINTER_UP&&e.getActionIndex()==0?1:0;
     lastX=e.getX(index);lastY=e.getY(index);return true;
   }
   protected void onDraw(android.graphics.Canvas canvas){
     if(closed)return;
     int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
     limit();
     if(buffer==null||buffer.getWidth()!=w||buffer.getHeight()!=h)
       buffer=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888);
     buffer.eraseColor(0xffdddddd);
     android.graphics.Canvas paper=new android.graphics.Canvas(buffer);
     float width=w*zoom;
     for(int i=0;i<offsets.length-1;i++){
       float top=offsets[i]*width-y,bottom=(offsets[i+1]-0.012f)*width-y;
       if(top>=h)break;if(bottom<=0)continue;
       try(android.graphics.pdf.PdfRenderer.Page page=pdf.openPage(i)){
         android.graphics.Rect clip=new android.graphics.Rect(0,Math.max(0,(int)top),w,Math.min(h,(int)Math.ceil(bottom)));
         if(clip.isEmpty())continue;
         paper.save();paper.clipRect(clip);paper.drawColor(0xffffffff);paper.restore();
         android.graphics.Matrix m=new android.graphics.Matrix();
         m.setScale(width/page.getWidth(),width/page.getWidth());m.postTranslate(-x,top);
         page.render(buffer,clip,m,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
       }catch(Exception ex){msg("No se pudo mostrar la página.");break;}
     }
     canvas.drawBitmap(buffer,0,0,null);
   }
   void release(){closed=true;pdf.close();buffer=null;}
 }
 void showPdf(java.io.File file){if(documentPopup!=null){documentPopup.dismiss();documentPopup=null;}try{android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(file,android.os.ParcelFileDescriptor.MODE_READ_ONLY);android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(fd);LinearLayout l=new LinearLayout(this);l.setOrientation(1);Button save=new Button(this);save.setText("Descargar PDF");save.setTextSize(12);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,dp(40));sp.gravity=android.view.Gravity.END;l.addView(save,sp);save.setOnClickListener(v->{try{if(file.length()>50000000)throw new Exception();exportPdf=java.nio.file.Files.readAllBytes(file.toPath());Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");i.putExtra(Intent.EXTRA_TITLE,"Documento-"+System.currentTimeMillis()+".pdf");startActivityForResult(i,724);}catch(Exception e){exportPdf=null;msg("No se pudo preparar la descarga");}});PdfZoom scroll=new PdfZoom(renderer);l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));AlertDialog d=new AlertDialog.Builder(this).setTitle("Documento PDF").setView(l).setPositiveButton("Cerrar",null).create();d.setOnDismissListener(x->{scroll.release();file.delete();});d.show();d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);d.getWindow().setLayout(-1,-1);}catch(Exception e){file.delete();msg("No se pudo abrir el PDF");}} private void savePdfResult(int result,Intent data){int request=724;if(request==724){try{if(result==RESULT_OK&&data!=null&&exportPdf!=null){try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){out.write(exportPdf);}msg("PDF guardado");}}catch(Exception e){msg("No se pudo guardar el PDF");}finally{exportPdf=null;}}} void downloadDocument(String url,String ua,String disposition,String mime,long length){if(url.startsWith("blob:https://trablisa.portaldelempleado.es/")){readBlob(web,url);return;}if(!trusted(url)){msg("Documento fuera del portal autorizado");return;}try{android.app.DownloadManager.Request req=new android.app.DownloadManager.Request(android.net.Uri.parse(url));String cookie=CookieManager.getInstance().getCookie(url);if(cookie!=null)req.addRequestHeader("Cookie",cookie);if(ua!=null)req.addRequestHeader("User-Agent",ua);String name=URLUtil.guessFileName(url,disposition,mime).replaceAll("[^a-zA-Z0-9._-]","_");req.setTitle(name);if(mime!=null&&!mime.isEmpty())req.setMimeType(mime);req.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);req.setDestinationInExternalFilesDir(this,android.os.Environment.DIRECTORY_DOWNLOADS,System.currentTimeMillis()+"-"+name);((android.app.DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(req);msg("Abre el documento desde la notificación de descarga");}catch(Exception e){msg("No se pudo descargar el documento");}} void backPage(){if(web!=null){if(web.canGoBack()){web.goBack();return;}web.destroy();web=null;pending=null;recoveryMode=false;home();}else super.onBackPressed();}
 @Override public void onBackPressed(){backPage();}
 void forgot(){if(web==null||web.getUrl()==null||!trusted(web.getUrl()))return;web.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return false;let a=[...document.querySelectorAll('a,button,input[type=button],input[type=submit],[role=button]')].find(x=>x.getClientRects().length&&/olvidad|olvidaste|olvidó|olvido|forgot|recuperar contraseña/i.test((x.innerText||x.value||x.getAttribute('aria-label')||'')));if(!a)return false;a.click();return true;})()",v->{if(!"true".equals(v))msg("No se encuentra el enlace. Abre la pantalla de inicio de sesión.");else web.postDelayed(()->fillRecoveryEmail(),700);});}
 void fill(){if(web==null||web.getUrl()==null||!trusted(web.getUrl()))return;String u=JSONObject.quote(selected),p=JSONObject.quote(accounts.optString(selected));web.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return;let p=document.querySelector('input[type=password],input[data-visible-password]');let u=document.querySelector('input[autocomplete=username],input[name*=usuario i],input[name*=user i],input[type=email],input[type=text]');if(!p||!u||document.querySelectorAll('input[type=password],input[data-visible-password]').length!==1)return;function set(e,v){if(e.value)return;if(e.type==='password'){e.type='text';e.setAttribute('data-visible-password','1');}e.value=v;e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));}set(u,"+u+");set(p,"+p+");})()",null);}
 String nextPassword(){String old=accounts.optString(selected);java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d+)$").matcher(old);return m.find()?old.substring(0,m.start())+new BigInteger(m.group()).add(BigInteger.ONE):old+"1";}
 void recover(){String mail=emails.optString(selected);if(mail.isEmpty()){email(selected);return;}pending=nextPassword();recoveryMode=true;web.evaluateJavascript("(function(){if(location.origin!==\'https://trablisa.portaldelempleado.es\')return;let a=[...document.querySelectorAll(\'a,button\')].find(x=>/olvidad|olvidaste|recuperar contraseña/i.test(x.innerText));if(a)a.click();})()",null);new AlertDialog.Builder(this).setMessage("Abre el formulario de recuperación. Pulsa Rellenar correo para introducir tu dirección y revisa antes de enviar.").setPositiveButton("Rellenar correo",(d,i)->web.evaluateJavascript("(function(){if(location.origin!==\'https://trablisa.portaldelempleado.es\')return;let e=document.querySelector(\'input[type=email],input[name*=email i],input[name*=correo i]\');if(e){e.value="+JSONObject.quote(mail)+";e.dispatchEvent(new Event(\'input\',{bubbles:true}));e.dispatchEvent(new Event(\'change\',{bubbles:true}));}})()",null)).setNegativeButton("Cancelar",null).show();}
 void fillRecoveryEmail(){if(web==null||!recoveryMode||emailSent||web.getUrl()==null||!trusted(web.getUrl()))return;String mail=emails.optString(selected);if(mail.isEmpty())return;WebView w=web;w.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es'||document.querySelector('input[type=password],input[data-visible-password]'))return false;let a=[...document.querySelectorAll('input[type=email],input[name*=email i],input[name*=correo i]')].filter(e=>e.getClientRects().length);if(a.length!==1)return false;let e=a[0];e.value="+JSONObject.quote(mail)+";e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));if(!e.form)return false;let b=[...e.form.querySelectorAll('button,input[type=submit]')].filter(x=>!x.disabled&&x.getClientRects().length&&/^(enviar|recuperar contraseña|aceptar|solicitar)$/i.test((x.innerText||x.value||'').trim()));if(b.length!==1)return false;b[0].click();return true;})()",v->{if(web==w&&"true".equals(v)){emailSent=true;msg("Solicitud enviada. Abre el enlace recibido por correo.");}});}
 void pasteRecovery(){EditText e=new EditText(this);e.setHint("Enlace recibido por correo");new AlertDialog.Builder(this).setTitle("Pegar enlace de recuperación").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,i)->{String url=e.getText().toString().trim();if(!trusted(url)){msg("Enlace fuera del portal autorizado");return;}Intent incoming=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url));handleIncoming(incoming);}).show();}
 void resetLink(){EditText e=new EditText(this);e.setHint("Enlace recibido por correo");new AlertDialog.Builder(this).setTitle("Pega el enlace de recuperación").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,i)->{String url=e.getText().toString().trim();if(!trusted(url)){msg("Enlace fuera del portal autorizado");return;}if(pending==null)pending=nextPassword();recoveryMode=false;verification=0;resetSubmitted=false;resetAuthorized=true;web.loadUrl(url);}).show();}

 void expiryCheck(){if(web==null||expiryPrompted||pending!=null||web.getUrl()==null||!trusted(web.getUrl()))return;WebView w=web;w.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return false;let t=document.body.innerText;return /contraseña.{0,100}(caducad|caducar|expirad|expirar|vencer)/i.test(t)||/(caducad|caducar|expirad|expirar).{0,100}contraseña/i.test(t)})()",v->{if(web==w&&"true".equals(v)&&!expiryPrompted){expiryPrompted=true;changePassword();}});}
 void changePassword(){if(web==null||selected==null||web.getUrl()==null||!trusted(web.getUrl()))return;WebView w=web;w.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return -1;let p=[...document.querySelectorAll('input[type=password],input[data-visible-password],input[autocomplete=new-password]')].filter(e=>e.getClientRects().length&&!e.disabled&&!e.readOnly);return p.length;})()",v->{if(web!=w)return;if("2".equals(v)||"3".equals(v)){if(pending==null)pending=nextPassword();recoveryMode=false;resetAuthorized=true;resetSubmitted=false;verification=0;resetFill();}else if("1".equals(v)){startRecovery();}else msg("No se reconoce el formulario de cambio de contraseña");});}
 void startRecovery(){if(web==null||selected==null)return;if(emails.optString(selected).isEmpty()){msg("Registra el correo en las credenciales");return;}EditText e=new EditText(this);e.setInputType(145);e.setText(nextPassword());new AlertDialog.Builder(this).setTitle("Nueva contraseña").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,i)->{pending=e.getText().toString();emailSent=false;recoveryMode=true;resetSubmitted=false;resetAuthorized=false;verification=0;forgot();}).show();}

 void resetFill(){if(web==null||pending==null||web.getUrl()==null||!trusted(web.getUrl()))return;WebView w=web;String user=selected, proposed=pending;if(resetSubmitted){verifyLogin(w,user,proposed);return;}w.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return false;let p=[...document.querySelectorAll('input[type=password],input[data-visible-password],input[autocomplete=new-password]')].filter(e=>e.getClientRects().length&&!e.disabled&&!e.readOnly);if(p.length!==2&&p.length!==3)return false;function set(e,v){Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(e,v);e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));}if(p.length===3)set(p.shift(),"+JSONObject.quote(accounts.optString(user))+");for(let e of p)set(e,"+JSONObject.quote(proposed)+");if(!"+resetAuthorized+")return false;let form=p[0].form;if(!form||p[1].form!==form)return false;let b=[...form.querySelectorAll('button,input[type=submit]')].filter(e=>!e.disabled&&e.getClientRects().length&&/^(enviar|aceptar|guardar|cambiar|cambiar contraseña|restablecer contraseña|confirmar|establecer contraseña)$/i.test((e.innerText||e.value||'').trim()));if(b.length!==1){b=[...form.querySelectorAll('button[type=submit],input[type=submit],button:not([type])')].filter(e=>!e.disabled&&e.getClientRects().length);}if(b.length!==1)return false;b[0].click();return true;})()",v->{if(web==w&&"true".equals(v)){resetSubmitted=true;w.postDelayed(()->{if(web==w)resetFill();},1500);}else if(web==w)msg("No se pudo enviar el formulario. Comprueba los campos y el botón CAMBIAR.");});}
 void confirmUnverified(String user,String proposed){new AlertDialog.Builder(this).setTitle("Confirmar nueva contraseña").setMessage("No se ha podido verificar el acceso automáticamente. Guarda la nueva contraseña solo si el portal ha confirmado el cambio o has comprobado que funciona.").setNegativeButton("Cancelar",null).setPositiveButton("Guardar nueva contraseña",(d,i)->{if(!user.equals(selected)||!proposed.equals(pending))return;String old=accounts.optString(user);try{accounts.put(user,proposed);save();pending=null;resetSubmitted=false;resetAuthorized=false;verification=0;recoveryMode=false;msg("Nueva contraseña guardada");portal();}catch(Exception ex){try{accounts.put(user,old);}catch(Exception ignored){}msg("No se pudo guardar la contraseña");}}).show();}
 void verifyLogin(WebView w,String user,String proposed){if(web!=w||!user.equals(selected)||!proposed.equals(pending))return;if(verification==0){verification=1;CookieManager.getInstance().removeAllCookies(v->{if(web==w&&verification==1)w.loadUrl(URL);});return;}if(verification==1){w.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return false;let p=[...document.querySelectorAll('input[type=password],input[data-visible-password]')].filter(e=>e.getClientRects().length);if(p.length!==1)return false;let f=p[0].form;if(!f)return false;let u=f.querySelector('input[autocomplete=username],input[name*=usuario i],input[name*=user i],input[type=email],input[type=text]');let b=[...f.querySelectorAll('button,input[type=submit]')].filter(e=>!e.disabled&&e.getClientRects().length&&/^(entrar|acceder|iniciar sesión|aceptar|login)$/i.test((e.innerText||e.value||'').trim()));if(!u||b.length!==1)return false;for(let [e,v] of [[u,"+JSONObject.quote(user)+"],[p[0],"+JSONObject.quote(proposed)+"]]){if(e.type==='password'){e.type='text';e.setAttribute('data-visible-password','1');}e.value=v;e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));}b[0].click();return true;})()",v->{if(web!=w)return;if("true".equals(v)){verification=2;w.postDelayed(()->{if(web==w)verifyLogin(w,user,proposed);},2500);}else {verification=3;confirmUnverified(user,proposed);}});return;}if(verification!=2)return;w.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return false;return !document.querySelector('input[type=password],input[data-visible-password]')&&[...document.querySelectorAll('a,button')].some(e=>e.getClientRects().length&&/^(cerrar sesión|salir de la sesión|logout)$/i.test((e.innerText||e.getAttribute('aria-label')||'').trim()));})()",v->{if(web!=w||verification!=2||!proposed.equals(pending))return;verification=3;if(!"true".equals(v)){confirmUnverified(user,proposed);return;}String old=accounts.optString(user);try{accounts.put(user,proposed);save();pending=null;resetSubmitted=false;resetAuthorized=false;verification=0;msg("Nueva contraseña verificada y guardada");CookieManager.getInstance().removeAllCookies(cleared->{if(web==w)w.loadUrl(URL);});}catch(Exception ex){try{accounts.put(user,old);}catch(Exception ignored){}msg("No se pudo guardar la nueva contraseña");}});}
 void renew(){String old=accounts.optString(selected);java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d+)$").matcher(old);String next=m.find()?old.substring(0,m.start())+new BigInteger(m.group()).add(BigInteger.ONE):old+"1";EditText e=new EditText(this);e.setInputType(145);e.setText(pending==null?next:pending);new AlertDialog.Builder(this).setTitle("Nueva contraseña propuesta").setMessage("Guarda aquí únicamente después de comprobar el acceso con la nueva contraseña.").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Guardar tras verificar",(d,i)->{try{accounts.put(selected,e.getText().toString());save();pending=null;recoveryMode=false;web.loadUrl(URL);}catch(Exception ex){msg("Error al guardar");}}).show();}
 private static final int EXPORT=901, IMPORT=902;
 private static final int MAX_COPY=4194304;
 private static final java.util.concurrent.ExecutorService COPIES=java.util.concurrent.Executors.newSingleThreadExecutor();
 SharedPreferences prefs(){return getPreferences(0);}
 boolean linked(){return prefs().contains("driveUri");}
 String protect(char[] password,android.net.Uri uri)throws Exception{
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
   c.init(Cipher.ENCRYPT_MODE,key());
   c.updateAAD(uri.toString().getBytes("UTF-8"));
   java.nio.ByteBuffer buf=java.nio.charset.StandardCharsets.UTF_8.encode(java.nio.CharBuffer.wrap(password));
   byte[] raw=new byte[buf.remaining()];buf.get(raw);
   try{return Base64.encodeToString(c.getIV(),2)+":"+Base64.encodeToString(c.doFinal(raw),2);}
   finally{java.util.Arrays.fill(raw,(byte)0);if(buf.hasArray())java.util.Arrays.fill(buf.array(),(byte)0);}
 }
 char[] reveal(String wrapped,String uri)throws Exception{
   String[] parts=wrapped.split(":");
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
   c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],2)));
   c.updateAAD(uri.getBytes("UTF-8"));
   byte[] raw=c.doFinal(Base64.decode(parts[1],2));
   try{
     java.nio.CharBuffer buf=java.nio.charset.StandardCharsets.UTF_8.decode(java.nio.ByteBuffer.wrap(raw));
     char[] pass=new char[buf.remaining()];buf.get(pass);
     if(buf.hasArray())java.util.Arrays.fill(buf.array(),' ');
     return pass;
   }finally{java.util.Arrays.fill(raw,(byte)0);}
 }
 void queueCopy(){
   if(!linked())return;
   String token=java.util.UUID.randomUUID().toString();
   prefs().edit().putString("dirty",token).apply();
   String path=prefs().getString("driveUri","");
   String wrapped=prefs().getString("driveKey","");
   final byte[] snapshot;
   try{snapshot=new JSONObject().put("accounts",accounts).put("emails",emails).put("labels",labels).put("night",prefs().getBoolean("night",false)).toString().getBytes("UTF-8");}
   catch(Exception ex){msg("Copia pendiente. Vuelve a intentarlo.");return;}
   COPIES.execute(()->{
     char[] pass=null;
     try{
       if(!token.equals(prefs().getString("dirty","")))return;
       if(snapshot.length>MAX_COPY-48)throw new java.io.IOException();
       pass=reveal(wrapped,path);
       byte[] encrypted=cryptCopy(true,snapshot,pass);
       if(!token.equals(prefs().getString("dirty","")))return;
       try(java.io.OutputStream out=getContentResolver().openOutputStream(android.net.Uri.parse(path),"wt")){out.write(encrypted);}
       runOnUiThread(()->{
         if(token.equals(prefs().getString("dirty","")))prefs().edit().remove("dirty").putLong("lastWrite",System.currentTimeMillis()).apply();
       });
     }catch(Exception ex){
       runOnUiThread(()->{if(token.equals(prefs().getString("dirty","")))msg("Copia pendiente. Revisa Drive y pulsa Reintentar en Copias.");});
     }finally{java.util.Arrays.fill(snapshot,(byte)0);if(pass!=null)java.util.Arrays.fill(pass,' ');}
   });
 }
 void copies(){
   if(!linked()){
     new AlertDialog.Builder(this).setTitle("Copia automática")
       .setMessage("Elige Google Drive y crea un archivo cifrado. Cada cambio sustituirá su contenido, incluso si eliminas el último usuario. Si ya tienes una copia, usa Restaurar para reutilizarla.")
       .setPositiveButton("Activar",(d,i)->startKey(false))
       .setNeutralButton("Restaurar",(d,i)->pickCopy(false))
       .setNegativeButton("Cancelar",null).show();
     return;
   }
   String status=prefs().contains("dirty")?"Copia pendiente":"Última escritura: "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(prefs().getLong("lastWrite",0)));
   new AlertDialog.Builder(this).setTitle("Copia automática activa\n"+status)
     .setItems(new String[]{prefs().contains("dirty")?"Reintentar":"Actualizar ahora","Restaurar desde archivo","Pasar al gestor de Android","Desactivar copia automática"},(d,i)->{
       if(i==0){queueCopy();msg("Actualizando copia…");}
       else if(i==1)pickCopy(false);
       else if(i==2)startKey(true);
       else new AlertDialog.Builder(this).setMessage("¿Desactivar las copias? El archivo permanecerá en Drive.").setNegativeButton("Cancelar",null).setPositiveButton("Desactivar",(x,y)->disconnect()).show();
     }).setNegativeButton("Cerrar",null).show();
 }
 void disconnect(){
   String previous=prefs().getString("driveUri","");
   prefs().edit().remove("driveUri").remove("driveKey").remove("dirty").remove("lastWrite").apply();
   if(!previous.isEmpty())try{getContentResolver().releasePersistableUriPermission(android.net.Uri.parse(previous),3);}catch(Exception ignored){}
 }
 String newKeyWrapped;
 void startKey(boolean migrate){
   if(accounts.length()==0){msg("Añade un usuario antes de activar la copia.");return;}
   if(Build.VERSION.SDK_INT<34){msg("La copia sin contraseña requiere Android 14 o superior y un gestor sincronizado.");return;}
   new AlertDialog.Builder(this).setTitle("Copia sin contraseña manual")
     .setMessage("Android guardará el secreto de cifrado en tu gestor de contraseñas. Elige un gestor sincronizado que puedas abrir en tu próximo móvil. Para restaurar necesitarás el mismo gestor y el archivo de Drive. "+(migrate?"Se volverá a cifrar la copia actual.":"Después elige la carpeta de Drive."))
     .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,i)->new ManagedBackup().create(migrate)).show();
 }
 void restoreOptions(android.net.Uri file){
   new AlertDialog.Builder(this).setTitle("Restaurar copia")
     .setItems(new String[]{"Usar el gestor de Android","Copia antigua con contraseña (2.2 o 2.3)"},(d,i)->{
       if(i==1){copyPassword(false,file);return;}
       if(Build.VERSION.SDK_INT<34){msg("Se necesita Android 14 o superior.");return;}
       new ManagedBackup().read(file);
     }).setNegativeButton("Cancelar",null).show();
 }
 @android.annotation.TargetApi(34)
 class ManagedBackup {
   final String prefix="androidx.credentials.BUNDLE_KEY_";
   final String type="android.credentials.TYPE_PASSWORD_CREDENTIAL";
   final android.credentials.CredentialManager manager=getSystemService(android.credentials.CredentialManager.class);
   void create(boolean migrate){
     try{
       byte[] random=new byte[32];new java.security.SecureRandom().nextBytes(random);
       String secret=Base64.encodeToString(random,2);java.util.Arrays.fill(random,(byte)0);
       String id="Portal · "+new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date());
       String sealed=protect(secret.toCharArray(),android.net.Uri.parse("portal:setup"));
       Bundle display=new Bundle();display.putCharSequence(prefix+"USER_ID",id);
       display.putParcelable(prefix+"CREDENTIAL_TYPE_ICON",android.graphics.drawable.Icon.createWithResource(MainActivity.this,getApplicationInfo().icon));
       Bundle data=new Bundle();data.putString(prefix+"ID",id);data.putString(prefix+"PASSWORD",secret);
       data.putBundle(prefix+"REQUEST_DISPLAY_INFO",display);
       data.putBoolean(prefix+"IS_AUTO_SELECT_ALLOWED",false);
       android.credentials.CreateCredentialRequest request=new android.credentials.CreateCredentialRequest.Builder(type,data,new Bundle()).build();
       manager.createCredential(MainActivity.this,request,null,getMainExecutor(),new android.os.OutcomeReceiver<android.credentials.CreateCredentialResponse,android.credentials.CreateCredentialException>(){
         public void onResult(android.credentials.CreateCredentialResponse response){
           if(isDestroyed()||isFinishing())return;
           newKeyWrapped=sealed;
           if(migrate)finishKey(true,android.net.Uri.parse(prefs().getString("driveUri","")));
           else pickCopy(true);
         }
         public void onError(android.credentials.CreateCredentialException error){msg("El gestor no guardó la credencial. La copia no se ha cambiado.");}
       });
     }catch(Exception e){msg("Activa un gestor de contraseñas sincronizado en Android.");}
   }
   void read(android.net.Uri file){
     try{
       Bundle options=new Bundle();options.putStringArrayList(prefix+"ALLOWED_USER_IDS",new java.util.ArrayList<String>());
       android.credentials.CredentialOption option=new android.credentials.CredentialOption.Builder(type,options,new Bundle()).build();
       android.credentials.GetCredentialRequest request=new android.credentials.GetCredentialRequest.Builder(new Bundle()).addCredentialOption(option).build();
       manager.getCredential(MainActivity.this,request,null,getMainExecutor(),new android.os.OutcomeReceiver<android.credentials.GetCredentialResponse,android.credentials.GetCredentialException>(){
         public void onResult(android.credentials.GetCredentialResponse response){
           if(isDestroyed()||isFinishing())return;
           Bundle data=response.getCredential().getData();
           String value=data.getString(prefix+"PASSWORD");
           if(value==null||!data.getString(prefix+"ID","").startsWith("Portal · ")){msg("Selecciona la credencial de la copia del Portal.");return;}
           transferCopy(false,file,value.toCharArray());
         }
         public void onError(android.credentials.GetCredentialException error){msg("No se pudo acceder al gestor. Comprueba la cuenta y la sincronización.");}
       });
     }catch(Exception e){msg("No se pudo abrir el gestor de Android.");}
   }
 }
 void finishKey(boolean writing,android.net.Uri file){
   try{char[] secret=reveal(newKeyWrapped,"portal:setup");newKeyWrapped=null;transferCopy(writing,file,secret);}
   catch(Exception ex){msg("Vuelve a iniciar la configuración de la copia.");}
 }
 void pickCopy(boolean writing){
   if(writing && accounts.length()==0){msg("Añade un usuario antes de crear la copia.");return;}
   Intent intent=new Intent(writing?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
   intent.addCategory(Intent.CATEGORY_OPENABLE);
   intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
   intent.setType(writing?"application/octet-stream":"*/*");
   if(writing)intent.putExtra(Intent.EXTRA_TITLE,"Portal-empleado.portal");
   try{startActivityForResult(intent,writing?EXPORT:IMPORT);}
   catch(ActivityNotFoundException ex){msg("No hay selector de archivos disponible.");}
 }
 EditText copyField(String hint){
   EditText field=new EditText(this);
   field.setHint(hint);
   field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
   field.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
   field.setSaveEnabled(false);
   return field;
 }
 void copyPassword(boolean writing,android.net.Uri uri){
   LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
   box.setPadding(dp(20),0,dp(20),0);
   EditText first=copyField("Contraseña de la copia"),again=copyField("Repetir contraseña");
   box.addView(first);if(writing)box.addView(again);
   AlertDialog dialog=new AlertDialog.Builder(this).setTitle(writing?"Proteger la copia":"Abrir la copia")
     .setMessage(writing?"Usa al menos 12 caracteres. Guarda la contraseña por separado. Sin ella no podrás recuperar la copia.":"Introduce la contraseña que elegiste al guardar la copia.")
     .setView(box).setNegativeButton("Cancelar",null).setPositiveButton(writing?"Guardar":"Abrir",null).show();
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
     if(first.length()<12){first.setError("Mínimo 12 caracteres");return;}
     if(writing&&!android.text.TextUtils.equals(first.getText(),again.getText())){again.setError("Las contraseñas no coinciden");return;}
     char[] pass=new char[first.length()];first.getText().getChars(0,pass.length,pass,0);
     first.setText("");again.setText("");dialog.dismiss();
     transferCopy(writing,uri,pass);
   });
 }
 static byte[] cryptCopy(boolean writing,byte[] input,char[] pass)throws Exception{
   byte[] header=new byte[32];
   if(writing){
     new java.security.SecureRandom().nextBytes(header);
     header[0]='P';header[1]='E';header[2]='C';header[3]=1;
   }else{
     if(input.length<48||input[0]!='P'||input[1]!='E'||input[2]!='C'||input[3]!=1)throw new java.io.IOException();
     System.arraycopy(input,0,header,0,32);
   }
   javax.crypto.spec.PBEKeySpec spec=new javax.crypto.spec.PBEKeySpec(pass,java.util.Arrays.copyOfRange(header,4,20),600000,256);
   byte[] raw;
   try{raw=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
   finally{spec.clearPassword();}
   Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
   try{cipher.init(writing?Cipher.ENCRYPT_MODE:Cipher.DECRYPT_MODE,new javax.crypto.spec.SecretKeySpec(raw,"AES"),new GCMParameterSpec(128,header,20,12));}
   finally{java.util.Arrays.fill(raw,(byte)0);}
   cipher.updateAAD(header);
   if(!writing)return cipher.doFinal(input,32,input.length-32);
   byte[] result=java.util.Arrays.copyOf(header,48+input.length);
   cipher.doFinal(input,0,input.length,result,32);
   return result;
 }
 void transferCopy(boolean writing,android.net.Uri uri,char[] pass){
   final byte[] snapshot;
   try{snapshot=writing?new JSONObject().put("accounts",accounts).put("emails",emails).put("labels",labels).put("night",night).toString().getBytes("UTF-8"):null;}
   catch(Exception e){java.util.Arrays.fill(pass,' ');msg("No se pudo preparar la copia.");return;}
   AlertDialog busy=new AlertDialog.Builder(this).setMessage(writing?"Cifrando y guardando…":"Verificando la copia…").setCancelable(false).show();
   COPIES.execute(()->{
     JSONObject decoded=null;boolean success=false;
     String wrapped=null;
     try{
       if(!writing||!uri.toString().equals(prefs().getString("driveUri","")))getContentResolver().takePersistableUriPermission(uri,3);
       wrapped=protect(pass,uri);
     }catch(Exception ignored){}
     final String secret=wrapped;
     try{
       if(writing){
         if(secret==null||snapshot.length>MAX_COPY-48)throw new java.io.IOException();
         byte[] encrypted=cryptCopy(true,snapshot,pass);
         try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(encrypted);}
       }else{
         java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
         try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
           byte[] buf=new byte[8192];int count;
           while((count=in.read(buf))!=-1){if(bytes.size()+count>MAX_COPY)throw new java.io.IOException();bytes.write(buf,0,count);}
         }
         byte[] plain=cryptCopy(false,bytes.toByteArray(),pass);
         try{decoded=new JSONObject(new String(plain,"UTF-8"));}finally{java.util.Arrays.fill(plain,(byte)0);}
         
         for(String group:new String[]{"accounts","emails","labels"}){
           JSONObject obj=decoded.getJSONObject(group);
           java.util.Iterator<String> it=obj.keys();
           while(it.hasNext()){String k=it.next();if(k.trim().isEmpty()||!(obj.get(k) instanceof String))throw new java.io.IOException();}
         }
         decoded.getBoolean("night");
       }
       success=true;
     }catch(Exception ignored){}finally{java.util.Arrays.fill(pass,' ');if(snapshot!=null)java.util.Arrays.fill(snapshot,(byte)0);}
     final JSONObject payload=decoded;final boolean ok=success;
     runOnUiThread(()->{
       if(isDestroyed()||isFinishing())return;
       busy.dismiss();
       if(!ok){msg(writing?"No se guardó la copia. Revisa la ubicación y vuelve a intentarlo.":"No se pudo abrir la copia. Comprueba la copia y la credencial seleccionada.");return;}
       if(writing){bindCopy(uri,secret);msg("Copia automática activada. Comprueba la sincronización en Drive.");return;}
       new AlertDialog.Builder(this).setTitle("Restaurar "+payload.optJSONObject("accounts").length()+" usuario(s)")
         .setMessage("Se sustituirán todos los usuarios y ajustes actuales por los de la copia. "+(secret==null?"La copia automática se desactivará porque falta permiso de escritura.":"Los próximos cambios actualizarán este archivo. Usa un solo teléfono para editarlo."))
         .setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,i)->restoreCopy(payload,uri,secret)).show();
     });
   });
 }
 void bindCopy(android.net.Uri uri,String secret){
   if(linked()&&!uri.toString().equals(prefs().getString("driveUri","")))disconnect();
   prefs().edit().putString("driveUri",uri.toString()).putString("driveKey",secret).remove("dirty").putLong("lastWrite",System.currentTimeMillis()).apply();
 }
 void restoreCopy(JSONObject payload,android.net.Uri uri,String secret){
   JSONObject a=accounts,e=emails,l=labels;
   try{
     accounts=payload.getJSONObject("accounts");emails=payload.getJSONObject("emails");labels=payload.getJSONObject("labels");
     storeVault(false);
   }catch(Exception error){accounts=a;emails=e;labels=l;msg("No se pudo guardar la restauración.");return;}
   if(secret!=null)bindCopy(uri,secret);else disconnect();
   getPreferences(0).edit().putBoolean("night",payload.optBoolean("night")).apply();
   selected=null;pending=null;verification++;web=null;home();msg(secret==null?"Copia restaurada. Activa la copia automática.":"Copia restaurada. Copia automática activa.");
 }
}
