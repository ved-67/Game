package com.vedant.footballtraining

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.view.*
import kotlin.math.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        setContentView(TrainingView(this))
    }
}

private data class Player(var x: Float, var y: Float, val team: Int, val number: Int)
private class TrainingView(context: android.content.Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val players = mutableListOf<Player>()
    private var ballX = 0f; private var ballY = 0f
    private var selected = 0
    private var joyX = 0f; private var joyY = 0f
    private var joyPointer = -1
    private var actionText = "FREE TRAINING"
    private var last = System.nanoTime()
    private var shootUntil = 0L
    private var passUntil = 0L
    private var sw = 1f; private var sh = 1f
    private var joystickCx = 100f; private var joystickCy = 100f
    private var sprint = false
    init {
        val blue = arrayOf(floatArrayOf(.15f,.5f),floatArrayOf(.25f,.2f),floatArrayOf(.25f,.38f),floatArrayOf(.25f,.62f),floatArrayOf(.25f,.8f),floatArrayOf(.42f,.18f),floatArrayOf(.42f,.38f),floatArrayOf(.42f,.62f),floatArrayOf(.42f,.82f),floatArrayOf(.65f,.38f),floatArrayOf(.65f,.62f))
        val red = arrayOf(floatArrayOf(.86f,.5f),floatArrayOf(.75f,.2f),floatArrayOf(.75f,.38f),floatArrayOf(.75f,.62f),floatArrayOf(.75f,.8f),floatArrayOf(.58f,.18f),floatArrayOf(.58f,.38f),floatArrayOf(.58f,.62f),floatArrayOf(.58f,.82f),floatArrayOf(.35f,.38f),floatArrayOf(.35f,.62f))
        blue.forEachIndexed { i,a -> players.add(Player(a[0],a[1],0,i+1)) }
        red.forEachIndexed { i,a -> players.add(Player(a[0],a[1],1,i+1)) }
        ballX=.5f; ballY=.5f
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int) { sw=w.toFloat(); sh=h.toFloat(); joystickCx=sw*.105f; joystickCy=sh*.79f }
    override fun onDraw(c:Canvas) {
        super.onDraw(c)
        val now=System.nanoTime(); val dt=((now-last)/1e9).toFloat().coerceIn(0f,.04f); last=now
        val pitch=RectF(sw*.055f,sh*.07f,sw*.945f,sh*.93f)
        p.color=Color.rgb(27,112,62); c.drawRect(0f,0f,sw,sh,p)
        p.color=Color.rgb(38,139,72); c.drawRect(pitch,p)
        p.color=Color.WHITE; p.style=Paint.Style.STROKE; p.strokeWidth=2.5f
        c.drawRect(pitch,p); c.drawLine(sw*.5f,pitch.top,sw*.5f,pitch.bottom,p)
        c.drawCircle(sw*.5f,sh*.5f,sh*.105f,p)
        c.drawRect(sw*.055f,sh*.34f,sw*.17f,sh*.66f,p); c.drawRect(sw*.83f,sh*.34f,sw*.945f,sh*.66f,p)
        c.drawRect(sw*.055f,sh*.42f,sw*.105f,sh*.58f,p); c.drawRect(sw*.895f,sh*.42f,sw*.945f,sh*.58f,p)
        p.style=Paint.Style.FILL
        // Move selected player using the on-screen joystick.
        val me=players[selected]
        val speed=if(sprint) .48f else .31f
        me.x=(me.x+joyX*speed*dt).coerceIn(.08f,.92f); me.y=(me.y+joyY*speed*dt).coerceIn(.1f,.9f)
        if (joyX!=0f || joyY!=0f) { ballX=me.x+.018f*joyX; ballY=me.y+.018f*joyY }
        players.forEachIndexed { i,pl ->
            val x=pl.x*sw; val y=pl.y*sh; val r=sh*.023f
            p.color=if(pl.team==0) Color.rgb(30,115,245) else Color.rgb(220,48,48)
            c.drawCircle(x,y,r,p)
            if(i==selected) { p.color=Color.YELLOW; p.style=Paint.Style.STROKE; p.strokeWidth=3f; c.drawCircle(x,y,r+5,p); p.style=Paint.Style.FILL }
            p.color=Color.WHITE; p.textAlign=Paint.Align.CENTER; p.textSize=sh*.018f; c.drawText(pl.number.toString(),x,y+sh*.006f,p)
        }
        p.color=Color.WHITE; c.drawCircle(ballX*sw,ballY*sh,sh*.012f,p); p.color=Color.BLACK; c.drawCircle(ballX*sw,ballY*sh,sh*.012f,p)
        // HUD
        p.color=0x99000000.toInt(); c.drawRoundRect(sw*.36f,sh*.015f,sw*.64f,sh*.065f,18f,18f,p)
        p.color=Color.WHITE; p.textAlign=Paint.Align.CENTER; p.textSize=sh*.027f; c.drawText(actionText,sw*.5f,sh*.052f,p)
        drawButton(c,sw*.84f,sh*.75f,sh*.055f,"SHOOT",0xffff9b32.toInt())
        drawButton(c,sw*.84f,sh*.88f,sh*.055f,"PASS",0xff3186ed.toInt())
        drawButton(c,sw*.72f,sh*.88f,sh*.055f,"SWITCH",0xff303d55.toInt())
        drawButton(c,sw*.72f,sh*.75f,sh*.055f,"SPRINT",if(sprint) 0xffc58a22.toInt() else 0xff303d55.toInt())
        // joystick
        p.color=0x66000000; c.drawCircle(joystickCx,joystickCy,sh*.09f,p)
        p.color=0xffdce8df.toInt(); c.drawCircle(joystickCx+joyX*sh*.045f,joystickCy+joyY*sh*.045f,sh*.035f,p)
        if(now<shootUntil || now<passUntil) { p.color=Color.YELLOW; p.textSize=sh*.025f; c.drawText(if(now<shootUntil) "SHOT!" else "PASS!",sw*.5f,sh*.12f,p) }
        postInvalidateOnAnimation()
    }
    private fun drawButton(c:Canvas,x:Float,y:Float,r:Float,label:String,color:Int) {
        p.color=color; c.drawCircle(x,y,r,p); p.color=Color.WHITE; p.textAlign=Paint.Align.CENTER; p.textSize=sh*.017f; c.drawText(label,x,y+r*.12f,p)
    }
    private fun hit(x:Float,y:Float,bx:Float,by:Float,r:Float)=hypot(x-bx,y-by)<r*1.35f
    override fun onTouchEvent(e:MotionEvent):Boolean {
        val x=e.x; val y=e.y; val r=sh*.09f
        when(e.actionMasked) {
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> {
                val idx=e.actionIndex; val tx=e.getX(idx); val ty=e.getY(idx)
                if(hypot(tx-joystickCx,ty-joystickCy)<r*1.8f) { joyPointer=e.getPointerId(idx); updateJoy(tx,ty) }
                else if(hit(tx,ty,sw*.84f,sh*.75f,r*.7f)) { shootUntil=System.nanoTime()+700_000_000; actionText="SHOT"; ballX=(players[selected].x+.16f).coerceIn(.08f,.92f); ballY=players[selected].y }
                else if(hit(tx,ty,sw*.84f,sh*.88f,r*.7f)) { passUntil=System.nanoTime()+700_000_000; actionText="PASS"; ballX=(players[selected].x+.12f).coerceIn(.08f,.92f); ballY=players[selected].y }
                else if(hit(tx,ty,sw*.72f,sh*.88f,r*.7f)) { selected=(selected+1)%11; actionText="PLAYER ${selected+1}" }
                else if(hit(tx,ty,sw*.72f,sh*.75f,r*.7f)) { sprint=!sprint; actionText=if(sprint) "SPRINT ON" else "FREE TRAINING" }
            }
            MotionEvent.ACTION_MOVE -> { if(joyPointer!=-1) { val i=e.findPointerIndex(joyPointer); if(i>=0) updateJoy(e.getX(i),e.getY(i)) } }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_UP -> { if(e.getPointerId(e.actionIndex)==joyPointer) { joyPointer=-1; joyX=0f; joyY=0f } }
        }
        return true
    }
    private fun updateJoy(x:Float,y:Float) { val dx=x-joystickCx; val dy=y-joystickCy; val d=hypot(dx,dy).coerceAtLeast(1f); val m=min(1f,d/(sh*.065f)); joyX=dx/d*m; joyY=dy/d*m }
}
