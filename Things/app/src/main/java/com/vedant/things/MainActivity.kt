package com.vedant.things

import android.app.*
import android.os.Bundle
import android.content.*
import android.database.sqlite.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.*
import android.widget.*
import android.content.ContentValues
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import java.text.SimpleDateFormat
import java.util.*

private const val BG=0xFF101114.toInt()
private const val PANEL=0xFF1B1D22.toInt()
private const val FG=0xFFF4F1EA.toInt()
private const val MUTED=0xFF9A9DA5.toInt()
private const val GOLD=0xFFD6B98C.toInt()

data class Entry(val id:Long,val title:String,val body:String,val day:String)

object Vault {
    private const val ALIAS="ThingsDiaryAES"
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(ALIAS,null) as? SecretKey)?.let{return it}
        val g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return g.generateKey()
    }
    fun enc(s:String):ByteArray { val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());return c.iv+c.doFinal(s.toByteArray(Charsets.UTF_8)) }
    fun dec(b:ByteArray):String { val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12)));return String(c.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8) }
}
class Store(c:Context):SQLiteOpenHelper(c,"things.db",null,1) {
    override fun onCreate(d:SQLiteDatabase){d.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY AUTOINCREMENT,title BLOB NOT NULL,body BLOB NOT NULL,day TEXT NOT NULL)")}
    override fun onUpgrade(d:SQLiteDatabase,o:Int,n:Int){}
    fun all():List<Entry>{val a=mutableListOf<Entry>();readableDatabase.rawQuery("SELECT id,title,body,day FROM entries ORDER BY day DESC,id DESC",null).use{c->while(c.moveToNext())a+=Entry(c.getLong(0),Vault.dec(c.getBlob(1)),Vault.dec(c.getBlob(2)),c.getString(3))};return a}
    fun save(e:Entry){val v=ContentValues().apply{put("title",Vault.enc(e.title));put("body",Vault.enc(e.body));put("day",e.day)};if(e.id==0L)writableDatabase.insert("entries",null,v) else writableDatabase.update("entries",v,"id=?",arrayOf(e.id.toString()))}
    fun delete(id:Long){writableDatabase.delete("entries","id=?",arrayOf(id.toString()))}
}
class MainActivity:Activity(){
    private lateinit var db:Store
    private lateinit var root:LinearLayout
    private val prefs by lazy{getSharedPreferences("security",MODE_PRIVATE)}
    private var locked=true
    private var editId=0L
    private var day=today()
    override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=BG;window.navigationBarColor=BG;db=Store(this);if(prefs.getString("hash",null)==null)setup() else lockScreen()}
    override fun onPause(){super.onPause();if(prefs.getString("hash",null)!=null)locked=true}
    override fun onResume(){super.onResume();if(::root.isInitialized && locked && prefs.getString("hash",null)!=null)lockScreen()}
    private fun today()=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
    private fun fmt(s:String)=try{SimpleDateFormat("d MMMM yyyy",Locale.getDefault()).format(SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(s)!!)}catch(e:Exception){s}
    private fun panel(c:Int=PANEL)=GradientDrawable().apply{setColor(c);cornerRadius=18f}
    private fun base(){root=LinearLayout(this).apply{orientation=1;setPadding(22,22,22,18);setBackgroundColor(BG)};setContentView(root)}
    private fun label(s:String,size:Float=15f,color:Int=FG,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)typeface=Typeface.DEFAULT_BOLD}
    private fun add(v:View,top:Int=10){root.addView(v,LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT).apply{topMargin=top})}
    private fun input(h:String,multi:Boolean=false)=EditText(this).apply{hint=h;setHintTextColor(MUTED);setTextColor(FG);textSize=16f;setPadding(15,12,15,12);background=panel();inputType=if(multi)InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE else InputType.TYPE_CLASS_TEXT;if(multi){minLines=8;gravity=Gravity.TOP}else setSingleLine(true)}
    private fun btn(s:String,primary:Boolean=false,click:()->Unit)=TextView(this).apply{text=s;textSize=15f;typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setTextColor(if(primary)BG else FG);setPadding(17,14,17,14);background=panel(if(primary)GOLD else PANEL);setOnClickListener{click()}}
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    private fun hash(pin:String):String{val salt=prefs.getString("salt",null)?.let{Base64.decode(it,Base64.NO_WRAP)}?:ByteArray(16).also{java.security.SecureRandom().nextBytes(it);prefs.edit().putString("salt",Base64.encodeToString(it,Base64.NO_WRAP)).apply()};val spec=PBEKeySpec(pin.toCharArray(),salt,120000,256);val out=javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded;spec.clearPassword();return Base64.encodeToString(out,Base64.NO_WRAP)}
    private fun setup(){base();add(label("THINGS",32f,GOLD,true),70);add(label("A quiet place for your everyday memories.",14f,MUTED));add(label("Create a 4–8 digit PIN",20f,FG,true),35);val a=input("Choose PIN").apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD};val b=input("Confirm PIN").apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD};add(a,18);add(b,10);add(btn("Create PIN",true){val x=a.text.toString();if(x.length !in 4..8||x.any{!it.isDigit()})toast("PIN must be 4–8 digits") else if(x!=b.text.toString())toast("PINs don't match") else{prefs.edit().putString("hash",hash(x)).apply();locked=false;home()}},18)}
    private fun lockScreen(){locked=true;base();add(label("THINGS",32f,GOLD,true),100);add(label("Your days, kept private.",14f,MUTED));add(label("Enter your PIN",20f,FG,true),35);val p=input("PIN").apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD};add(p,18);add(btn("Unlock",true){if(hash(p.text.toString())==prefs.getString("hash","")){locked=false;home()}else{p.setText("");toast("Incorrect PIN")}},12)}
    private fun home(q:String=""){locked=false;base();val head=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL};val names=LinearLayout(this).apply{orientation=1};names.addView(label("Things",30f,GOLD,true));names.addView(label(SimpleDateFormat("EEEE, d MMMM yyyy",Locale.getDefault()).format(Date()),12f,MUTED));head.addView(names,LinearLayout.LayoutParams(0,-2,1f));head.addView(btn("+ New",true){editor(null)});root.addView(head);val search=input("Search memories…").apply{setText(q)};add(search,20);search.setOnEditorActionListener{_,_,_->home(search.text.toString());true};val scroll=ScrollView(this);val list=LinearLayout(this).apply{orientation=1};db.all().filter{q.isBlank()||it.title.contains(q,true)||it.body.contains(q,true)||it.day.contains(q,true)}.forEach{e->val card=LinearLayout(this).apply{orientation=1;setPadding(15,14,15,14);background=panel()};card.addView(label(fmt(e.day),12f,GOLD,true));card.addView(label(e.title.ifBlank{"Untitled day"},19f,FG,true).apply{setPadding(0,5,0,4)});card.addView(label(e.body.replace('\n',' ').take(125),13f,MUTED));card.setOnClickListener{editor(e)};list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=10})};if(list.childCount==0)list.addView(label(if(q.isBlank())"No memories yet.\n\nTap + New to write about your day." else "No matching memories.",15f,MUTED).apply{gravity=Gravity.CENTER;setPadding(0,55,0,55)});scroll.addView(list);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=15});add(label("${db.all().size} memories saved on this device",11f,MUTED),10)}
    private fun editor(e:Entry?){editId=e?.id?:0L;day=e?.day?:today();base();val bar=LinearLayout(this).apply{orientation=0};bar.addView(btn("‹ Back"){home()});bar.addView(label(if(e==null)"  New memory" else "  Edit memory",19f,FG,true).apply{gravity=Gravity.CENTER_VERTICAL});root.addView(bar);add(label("DATE",11f,GOLD,true),22);add(btn(fmt(day)){val p=day.split("-").map{it.toInt()};DatePickerDialog(this,{_,y,m,d->day=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d);toast("Date set to ${fmt(day)}")},p[0],p[1]-1,p[2]).show()},7);add(label("TITLE",11f,GOLD,true),18);val title=input("Give this day a title").apply{setText(e?.title?:"")};add(title,7);add(label("YOUR DAY",11f,GOLD,true),18);val body=input("What happened today? Write anything…",true).apply{setText(e?.body?:"")};root.addView(body,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=7;bottomMargin=10});add(btn("Save memory",true){val t=title.text.toString().trim();val b=body.text.toString().trim();if(t.isBlank()&&b.isBlank())toast("Write something first")else{db.save(Entry(editId,t,b,day));home()}},3);if(e!=null)add(btn("Delete memory"){AlertDialog.Builder(this).setTitle("Delete memory?").setMessage("This cannot be undone.").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->db.delete(e.id);home()}.show()},8)}
}
