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
 JSONObject accounts=new JSONObject(); String selected; WebView web;
 javax.crypto.SecretKey key() throws Exception {
 KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
 if(!ks.containsAlias("portal")){KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder("portal",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());g.generateKey();}
 return (javax.crypto.SecretKey)ks.getKey("portal",null);
 }
 void save() throws Exception {Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());String v=Base64.encodeToString(c.getIV(),2)+":"+Base64.encodeToString(c.doFinal(accounts.toString().getBytes("UTF-8")),2);if(!getPreferences(0).edit().putString("vault",v).commit())throw new Exception("save");}
 void load() throws Exception {String v=getPreferences(0).getString("vault","");if(v.isEmpty())return;String[] p=v.split(":");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],2)));accounts=new JSONObject(new String(c.doFinal(Base64.decode(p[1],2)),"UTF-8"));}
 void msg(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 public void onCreate(Bundle b){super.onCreate(b);try{load();home();}catch(Exception e){msg("No se pueden abrir las credenciales");finish();}}
 LinearLayout panel(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,40,24,24);return l;}
 void button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->r.run());l.addView(b);}
 String[] names(){java.util.ArrayList<String> a=new java.util.ArrayList<>();accounts.keys().forEachRemaining(a::add);return a.toArray(new String[0]);}
 void choose(java.util.function.Consumer<String> action){String[] a=names();if(a.length==0){edit(null);return;}new AlertDialog.Builder(this).setTitle("Seleccionar usuario").setItems(a,(d,i)->action.accept(a[i])).show();}
 void home(){LinearLayout l=panel();TextView t=new TextView(this);t.setText("Mi Portal Trablisa");t.setTextSize(26);l.addView(t);button(l,"Acceder al portal",()->choose(n->{selected=n;portal();}));button(l,"Añadir usuario",()->edit(null));button(l,"Editar usuario",()->choose(this::edit));button(l,"Eliminar usuario",()->choose(n->new AlertDialog.Builder(this).setMessage("¿Eliminar "+n+"?").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,i)->{try{accounts.remove(n);save();}catch(Exception e){msg("Error al guardar");}}).show()));setContentView(l);}
 void edit(String n){LinearLayout l=panel();EditText u=new EditText(this),p=new EditText(this);u.setHint("Usuario");p.setHint("Contraseña");p.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);if(n!=null){u.setText(n);p.setText(accounts.optString(n));}l.addView(u);l.addView(p);new AlertDialog.Builder(this).setTitle("Credenciales").setView(l).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,i)->{try{String s=u.getText().toString().trim();if(s.isEmpty()||p.length()==0){msg("Campos obligatorios");return;}if(n!=null&&!n.equals(s))accounts.remove(n);accounts.put(s,p.getText().toString());save();}catch(Exception e){msg("Error al guardar");}}).show();}
 boolean trusted(String s){android.net.Uri u=android.net.Uri.parse(s);return "https".equals(u.getScheme())&&"trablisa.portaldelempleado.es".equalsIgnoreCase(u.getHost())&& (u.getPort()==-1||u.getPort()==443);}
 void portal(){LinearLayout l=panel();button(l,"Rellenar credenciales",()->fill());button(l,"Renovar contraseña",()->renew());button(l,"Volver",()->{web.destroy();home();});web=new WebView(this);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return !trusted(r.getUrl().toString());}public void onPageFinished(WebView w,String url){if(trusted(url))fill();}});l.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);CookieManager.getInstance().removeAllCookies(v->web.loadUrl(URL));}
 void fill(){if(web==null||web.getUrl()==null||!trusted(web.getUrl()))return;String u=JSONObject.quote(selected),p=JSONObject.quote(accounts.optString(selected));web.evaluateJavascript("(function(){if(location.origin!=='https://trablisa.portaldelempleado.es')return;let p=document.querySelector('input[type=password]');let u=document.querySelector('input[autocomplete=username],input[name*=usuario i],input[name*=user i],input[type=email],input[type=text]');if(!p||!u||document.querySelectorAll('input[type=password]').length!==1)return;function set(e,v){if(e.value)return;e.value=v;e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));}set(u,"+u+");set(p,"+p+");})()",null);}
 void renew(){String old=accounts.optString(selected);java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d+)$").matcher(old);String next=m.find()?old.substring(0,m.start())+new BigInteger(m.group()).add(BigInteger.ONE):old+"1";EditText e=new EditText(this);e.setInputType(129);e.setText(next);new AlertDialog.Builder(this).setTitle("Nueva contraseña propuesta").setMessage("Solicita el correo desde el portal. Cambia la contraseña mediante su enlace. Guarda aquí únicamente después de comprobar el acceso con la nueva contraseña.").setView(e).setNegativeButton("Cancelar",null).setNeutralButton("Abrir correo",(d,i)->{try{startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL));}catch(Exception ex){msg("Abre tu correo manualmente");}}).setPositiveButton("Guardar tras verificar",(d,i)->{try{accounts.put(selected,e.getText().toString());save();}catch(Exception ex){msg("Error al guardar");}}).show();}
}
