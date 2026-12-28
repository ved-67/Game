import * as pc from 'playcanvas';
import './style.css';

type Mode = 'training' | 'penalty' | 'five' | 'story';
type Player = { root: pc.Entity; home: pc.Vec3; team: number; index: number; speed: number };
const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const canvas = $('game-canvas') as HTMLCanvasElement;
const menu = $('menu'), pauseMenu = $('pause-menu'), hud = $('hud');
const toast = $('toast');
let app: pc.AppBase;
let mode: Mode = 'training';
let paused = true;
let elapsed = 0;
let selected = 0;
let sprinting = false;
let joystick = { x: 0, y: 0, active: false };
let cameraMode: 'broadcast' | 'follow' = 'broadcast';
let quality = 'Medium';
let score = 0;
let playerTeam: Player[] = [];
let opponentTeam: Player[] = [];
let allPlayers: Player[] = [];
let ball: pc.Entity;
let ballVelocity = new pc.Vec3();
let camera: pc.Entity;
let cameraTarget = new pc.Vec3(0, 0, 0);
let playerInput = new pc.Vec3();
let shotCooldown = 0;
let penaltyAim = 0;
let penaltyPower = 0.65;
let penaltyCurve = 0;
let penaltyShots = 0;
let keeper: pc.Entity;
const pitchW = 105, pitchL = 68;
const clamp = (v:number,a:number,b:number) => Math.max(a,Math.min(b,v));
const v3 = (x:number,y:number,z:number) => new pc.Vec3(x,y,z);

function material(color: pc.Color, metalness=0, roughness=0.8) {
  const m = new pc.StandardMaterial();
  m.diffuse = color; m.metalness = metalness; m.shininess = (1-roughness)*100;
  m.useMetalness = true; m.update(); return m;
}
const mats = {
  grass: material(new pc.Color(0.075,0.17,0.105),0,0.96),
  stripe: material(new pc.Color(0.11,0.22,0.13),0,0.95),
  line: material(new pc.Color(0.83,0.86,0.82),0,0.7),
  blue: material(new pc.Color(0.035,0.16,0.48),0.12,0.55),
  red: material(new pc.Color(0.55,0.055,0.045),0.08,0.58),
  skin: material(new pc.Color(0.62,0.39,0.25),0,0.75),
  dark: material(new pc.Color(0.018,0.026,0.035),0.25,0.7),
  ball: material(new pc.Color(0.9,0.9,0.82),0.04,0.35),
  metal: material(new pc.Color(0.32,0.38,0.42),0.72,0.32),
  net: material(new pc.Color(0.65,0.72,0.72),0,0.85)
};
function addBox(name:string, pos:pc.Vec3, scale:pc.Vec3, mat:pc.StandardMaterial, parent=app.root) {
  const e = new pc.Entity(name); e.addComponent('render',{type:'box',material:mat});
  e.setPosition(pos); e.setLocalScale(scale); parent.addChild(e); return e;
}
function addSphere(name:string,pos:pc.Vec3,scale:pc.Vec3,mat:pc.StandardMaterial,parent=app.root) {
  const e=new pc.Entity(name);e.addComponent('render',{type:'sphere',material:mat});e.setPosition(pos);e.setLocalScale(scale);parent.addChild(e);return e;
}
function makePlayer(team:number,index:number,x:number,z:number):Player {
  const root=new pc.Entity((team===0?'Blue':'Red')+' player '+index);
  const kit=team===0?mats.blue:mats.red;
  const torso=new pc.Entity('shirt');torso.addComponent('render',{type:'capsule',material:kit});torso.setLocalScale(0.72,1.05,0.42);torso.setPosition(0,1.05,0);root.addChild(torso);
  const head=new pc.Entity('head');head.addComponent('render',{type:'sphere',material:mats.skin});head.setLocalScale(0.34,0.34,0.34);head.setPosition(0,1.78,0);root.addChild(head);
  const shorts=new pc.Entity('shorts');shorts.addComponent('render',{type:'box',material:mats.dark});shorts.setLocalScale(0.55,0.38,0.4);shorts.setPosition(0,0.55,0);root.addChild(shorts);
  for(const side of [-1,1]){const leg=new pc.Entity('leg');leg.addComponent('render',{type:'capsule',material:mats.dark});leg.setLocalScale(0.19,0.58,0.2);leg.setPosition(side*0.17,0.22,0);root.addChild(leg);}
  app.root.addChild(root);root.setPosition(x,0,z);
  return {root,home:v3(x,0,z),team,index,speed:5.2};
}
function buildPitch() {
  addBox('pitch',v3(0,-0.28,0),v3(pitchW,0.5,pitchL),mats.grass);
  for(let i=0;i<10;i++) addBox('mowing stripe',v3(-47.25+i*10.5,-0.018,0),v3(5.25,0.018,67.7),i%2?mats.grass:mats.stripe);
  const line=(x:number,z:number,w:number,d:number)=>addBox('pitch line',v3(x,0.01,z),v3(w,0.025,d),mats.line);
  line(0,-33.6,105,0.16);line(0,33.6,105,0.16);line(-52.4,0,0.16,67.2);line(52.4,0,0.16,67.2);line(0,0,0.14,67.2);
  const circle=new pc.Entity('centre circle');circle.addComponent('render',{type:'torus',material:mats.line});circle.setPosition(0,0.02,0);circle.setLocalScale(9.15,0.035,9.15);app.root.addChild(circle);
  for(const side of [-1,1]){
    const z=side*33.9;
    addBox('goal post',v3(-3.66,1.22,z),v3(0.16,2.44,0.16),mats.line);
    addBox('goal post',v3(3.66,1.22,z),v3(0.16,2.44,0.16),mats.line);
    addBox('crossbar',v3(0,2.44,z),v3(7.45,0.16,0.16),mats.line);
    addBox('net roof',v3(0,1.22,z+side*1.5),v3(7.2,0.08,3),mats.net);
    for(let i=0;i<8;i++) addBox('net strand',v3(-3.5+i,1.15,z+side*1.5),v3(0.025,2.2,2.8),mats.net);
  }
  // Stadium bowl, roof rim and floodlight masts.
  for(let side of [-1,1]){
    addBox('stand lower',v3(0,2.5,side*43),v3(112,5,13),mats.dark);
    addBox('stand upper',v3(0,6.5,side*49),v3(112,4,7),mats.metal);
  }
  for(let side of [-1,1]) for(let end of [-1,1]){
    addBox('floodlight tower',v3(side*58,14,end*37),v3(1.2,28,1.2),mats.metal);
    const lamp=addBox('lamp bank',v3(side*58,27,end*37),v3(8,2,1),mats.line);
  }
  // Perimeter dark ground and sky mood.
  addBox('stadium apron',v3(0,-0.62,0),v3(190,0.12,150),mats.dark);
  const sun=new pc.Entity('stadium key light');sun.addComponent('light',{type:'directional',color:new pc.Color(0.72,0.79,1),intensity:1.7,castShadows:true,shadowResolution:1024});sun.setEulerAngles(48,35,0);app.root.addChild(sun);
  for(const p of [v3(-42,22,-30),v3(42,22,-30),v3(-42,22,30),v3(42,22,30)]){
    const l=new pc.Entity('floodlight');l.addComponent('light',{type:'spot',color:new pc.Color(0.72,0.82,1),intensity:7,range:90,innerConeAngle:35,outerConeAngle:65,castShadows:false});l.setPosition(p);l.lookAt(0,0,0);app.root.addChild(l);
  }
}
function resetTeams() {
  for(const p of allPlayers)p.root.destroy();
  playerTeam=[];opponentTeam=[];allPlayers=[];selected=0;
  const blue=mode==='five'?[[0,0],[-12,-8],[-12,8],[-25,-8],[-25,8],[-42,0]]:[[0,0],[-12,-10],[-12,10],[-25,-22],[-25,-7],[-25,7],[-25,22],[-39,-25],[-39,-8],[-39,8],[-39,25]];
  const red=mode==='five'?[[0,0],[12,-8],[12,8],[25,-8],[25,8],[42,0]]:[[0,0],[12,-10],[12,10],[25,-22],[25,-7],[25,7],[25,22],[39,-25],[39,-8],[39,8],[39,25]];
  blue.forEach((a,i)=>playerTeam.push(makePlayer(0,i,a[0],a[1])));
  red.forEach((a,i)=>opponentTeam.push(makePlayer(1,i,a[0],a[1])));
  allPlayers=[...playerTeam,...opponentTeam];
  if(mode==='penalty'){
    for(const p of allPlayers) p.root.enabled=false;
    const kicker=playerTeam[0];kicker.root.enabled=true;kicker.root.setPosition(0,0,18);
    keeper.enabled=true;keeper.setPosition(0,0,-32);
  }
}
function buildScene() {
  buildPitch();
  ball=addSphere('match ball',v3(0,0.38,0),v3(0.44,0.44,0.44),mats.ball);
  ballVelocity=v3(0,0,0);
  keeper=new pc.Entity('goalkeeper');keeper.addComponent('render',{type:'capsule',material:mats.red});keeper.setLocalScale(0.72,1.6,0.7);keeper.setPosition(0,0,-32);app.root.addChild(keeper);
  resetTeams();
}
function setMode(next:Mode) {
  mode=next;elapsed=0;score=0;penaltyShots=0;
  $('mode-label').textContent=({training:'FREE TRAINING · NIGHT SESSION',penalty:'PENALTY SHOOTOUT · FINAL KICK',five:'FIVE-A-SIDE · STREET RULES',story:'CHAPTER 01 · STREET TOURNAMENT'} as Record<Mode,string>)[mode];
  $('scorebar').querySelector('span')!.textContent=mode==='penalty'?'PENALTIES':mode==='five'?'FIVE-A-SIDE':mode==='story'?'STREET CUP':'TRAINING';
  $('score').textContent=mode==='penalty'?'0 / 5':'0 — 0';
  menu.classList.add('hidden');pauseMenu.classList.add('hidden');hud.classList.remove('hidden');paused=false;
  resetTeams();ball.setPosition(0,0.4,mode==='penalty'?24:0);ballVelocity=v3(0,0,0);
  showToast(mode==='training'?'Free Training · 22 players on the pitch':mode==='penalty'?'Drag to aim, hold power, then shoot':mode==='five'?'Five-a-side match started':'Street Tournament · Chapter 1');
}
function showToast(message:string){toast.textContent=message;toast.classList.add('show');window.setTimeout(()=>toast.classList.remove('show'),2300);}
function pause(){paused=true;pauseMenu.classList.remove('hidden');}
function resume(){paused=false;pauseMenu.classList.add('hidden');}
function moveSelected(dt:number) {
  const p=playerTeam[selected];if(!p)return;
  const dx=playerInput.x+joystick.x,dz=playerInput.z+joystick.y;
  const len=Math.hypot(dx,dz);
  if(len>0.08){
    const speed=sprinting?8.2:5.2;
    const nx=dx/Math.max(1,len),nz=dz/Math.max(1,len);
    const pos=p.root.getPosition().clone();pos.x+=nx*speed*dt;pos.z+=nz*speed*dt;
    pos.x=clamp(pos.x,-50,50);pos.z=clamp(pos.z,-31,31);p.root.setPosition(pos);
    p.root.lookAt(pos.x+nx,0,pos.z+nz);
    const b=ball.getPosition();
    if(Math.hypot(b.x-pos.x,b.z-pos.z)<1.35){ball.setPosition(pos.x+nx*0.95,0.42,pos.z+nz*0.95);ballVelocity.x=nx*2.8;ballVelocity.z=nz*2.8;}
  }
}
function shoot(power=15,curve=0) {
  const p=playerTeam[selected];if(!p||shotCooldown>0)return;
  const pos=p.root.getPosition(),b=ball.getPosition();
  if(Math.hypot(b.x-pos.x,b.z-pos.z)>3.2){showToast('Move closer to the ball');return;}
  const dir=mode==='penalty'?v3(Math.sin(penaltyAim)*0.28,0.16,-1):v3(0.08,0.16,1);
  dir.normalize();ball.setPosition(pos.x+dir.x*1.1,0.45,pos.z+dir.z*1.1);
  ballVelocity=dir.mulScalar(power);ballVelocity.x+=curve;
  shotCooldown=0.55;
}
function passBall(){
  const p=playerTeam[selected];if(!p)return;const b=ball.getPosition(),pos=p.root.getPosition();
  if(Math.hypot(b.x-pos.x,b.z-pos.z)>3.5){showToast('Get closer to the ball');return;}
  const target=playerTeam.filter(q=>q!==p).sort((a,b)=>a.root.getPosition().distance(pos)-b.root.getPosition().distance(pos))[0];
  if(!target)return;const d=target.root.getPosition().clone().sub(pos);d.y=0.08;d.normalize();
  ball.setPosition(pos.x+d.x,0.42,pos.z+d.z);ballVelocity=d.mulScalar(12);shotCooldown=0.4;
}
function updateBall(dt:number){
  const pos=ball.getPosition().clone();
  ballVelocity.y-=9.81*dt;pos.add(ballVelocity.clone().mulScalar(dt));
  if(pos.y<0.22){pos.y=0.22;if(ballVelocity.y<0)ballVelocity.y*=-0.42;ballVelocity.x*=0.985;ballVelocity.z*=0.985;}
  if(Math.abs(pos.x)>52){pos.x=clamp(pos.x,-52,52);ballVelocity.x*=-0.65;}
  if(Math.abs(pos.z)>34){pos.z=clamp(pos.z,-34,34);ballVelocity.z*=-0.65;}
  // Lightweight Magnus-style lateral bend from spin/curve.
  ballVelocity.x+=-ballVelocity.z*0.002*dt;
  ballVelocity.x*=Math.pow(0.994,dt*60);ballVelocity.z*=Math.pow(0.994,dt*60);
  if(ballVelocity.length()<0.16)ballVelocity.set(0,0,0);
  ball.setPosition(pos);ball.rotate(ballVelocity.z*dt*18,0,-ballVelocity.x*dt*18);
  if(mode==='penalty'&&pos.z<-32&&Math.abs(pos.x)<3.7&&pos.y<2.4){
    score++;penaltyShots++;$('score').textContent=score+' / '+penaltyShots;
    showToast('GOAL! Top corner.');ballVelocity.set(0,0,0);ball.setPosition(0,0.4,24);
    if(penaltyShots>=5){showToast('Shootout complete · '+score+' goals');penaltyShots=0;score=0;}
  }
}
function updateAI(dt:number){
  const b=ball.getPosition();
  for(const p of opponentTeam){
    const pos=p.root.getPosition().clone();
    const d=b.clone().sub(pos);d.y=0;const dist=d.length();
    if(dist>1.5&&dist<30){d.normalize();pos.add(d.mulScalar(2.7*dt));p.root.setPosition(pos);p.root.lookAt(b.x,0,b.z);}
  }
  for(const p of playerTeam){if(p.index===selected||!p.root.enabled)continue;
    const pos=p.root.getPosition(),home=p.home;
    if(pos.distance(home)>2.5){const d=home.clone().sub(pos);d.y=0;d.normalize();p.root.setPosition(pos.clone().add(d.mulScalar(1.7*dt)));}
  }
}
function updateCamera(dt:number){
  const p=playerTeam[selected];if(!p)return;const pos=p.root.getPosition();
  const target=mode==='penalty'?v3(0,1,4):pos.clone().add(v3(0,1.2,0));
  cameraTarget.lerp(cameraTarget,target,1-Math.pow(0.001,dt));
  const desired=cameraMode==='follow'?v3(pos.x,10,pos.z+15):v3(pos.x*0.22,33,pos.z+48);
  const current=camera.getPosition().clone();current.lerp(current,desired,1-Math.pow(0.002,dt));camera.setPosition(current);camera.lookAt(cameraTarget);
}
function switchPlayer(){selected=(selected+1)%playerTeam.length;showToast('Player '+(selected+1)+' selected');}
function inputSetup(){
  window.addEventListener('keydown',e=>{
    if(['ArrowUp','ArrowDown','ArrowLeft','ArrowRight',' '].includes(e.key))e.preventDefault();
    if(e.key==='Escape'||e.key==='p')paused?resume():pause();
    if(paused)return;
    if(e.key.toLowerCase()==='w'||e.key==='ArrowUp')playerInput.z=-1;
    if(e.key.toLowerCase()==='s'||e.key==='ArrowDown')playerInput.z=1;
    if(e.key.toLowerCase()==='a'||e.key==='ArrowLeft')playerInput.x=-1;
    if(e.key.toLowerCase()==='d'||e.key==='ArrowRight')playerInput.x=1;
    if(e.key==='Shift')sprinting=true;
    if(e.key===' ')shoot(17);
    if(e.key.toLowerCase()==='e')passBall();
    if(e.key==='Tab'){e.preventDefault();switchPlayer();}
  });
  window.addEventListener('keyup',e=>{
    if(e.key.toLowerCase()==='w'||e.key.toLowerCase()==='s'||e.key==='ArrowUp'||e.key==='ArrowDown')playerInput.z=0;
    if(e.key.toLowerCase()==='a'||e.key.toLowerCase()==='d'||e.key==='ArrowLeft'||e.key==='ArrowRight')playerInput.x=0;
    if(e.key==='Shift')sprinting=false;
  });
  const joy=$('joystick'),stick=$('stick');let joyId:number|null=null;
  const joyMove=(e:PointerEvent)=>{const r=joy.getBoundingClientRect();const cx=r.left+r.width/2,cy=r.top+r.height/2;const dx=e.clientX-cx,dy=e.clientY-cy;const max=r.width*0.34;const len=Math.min(max,Math.hypot(dx,dy));const a=Math.atan2(dy,dx);const x=Math.cos(a)*len,y=Math.sin(a)*len;stick.style.transform=`translate(${x}px,${y}px)`;joystick.x=x/max;joystick.y=y/max;};
  joy.addEventListener('pointerdown',e=>{joyId=e.pointerId;joystick.active=true;joy.setPointerCapture(e.pointerId);joyMove(e);});
  joy.addEventListener('pointermove',e=>{if(joyId===e.pointerId)joyMove(e);});
  const joyEnd=(e:PointerEvent)=>{if(joyId===e.pointerId){joyId=null;joystick.active=false;joystick.x=0;joystick.y=0;stick.style.transform='translate(0,0)';}};
  joy.addEventListener('pointerup',joyEnd);joy.addEventListener('pointercancel',joyEnd);
  $('shoot-btn').addEventListener('pointerdown',()=>{if(mode==='penalty')shoot(20+penaltyPower*12,penaltyCurve);else shoot(15+sprintBonus());});
  $('pass-btn').addEventListener('pointerdown',passBall);
  $('switch-btn').addEventListener('pointerdown',switchPlayer);
  $('skill-btn').addEventListener('pointerdown',()=>{const p=playerTeam[selected];if(p){p.root.rotate(0,65,0);showToast('Skill move');}});
  $('sprint-btn').addEventListener('pointerdown',()=>sprinting=true);$('sprint-btn').addEventListener('pointerup',()=>sprinting=false);$('sprint-btn').addEventListener('pointercancel',()=>sprinting=false);
  $('reset-btn').addEventListener('click',()=>{ball.setPosition(0,0.4,0);ballVelocity.set(0,0,0);});
}
function sprintBonus(){return sprinting?4:0;}
function bindUI(){
  document.querySelectorAll<HTMLButtonElement>('[data-mode]').forEach(b=>b.addEventListener('click',()=>setMode(b.dataset.mode as Mode)));
  $('pause-btn').addEventListener('click',pause);$('resume-btn').addEventListener('click',resume);
  $('menu-btn').addEventListener('click',()=>{paused=true;hud.classList.add('hidden');pauseMenu.classList.add('hidden');menu.classList.remove('hidden');});
  $('camera-mode').addEventListener('change',e=>cameraMode=(e.target as HTMLSelectElement).value as 'broadcast'|'follow');
  $('quality').addEventListener('change',e=>{quality=(e.target as HTMLSelectElement).value;showToast(quality+' quality selected');});
}
async function start(){
  const device=await pc.createGraphicsDevice(canvas,{deviceTypes:[pc.DEVICETYPE_WEBGPU,pc.DEVICETYPE_WEBGL2],antialias:true,alpha:false});
  const options=new pc.AppOptions();options.graphicsDevice=device;
  options.componentSystems=[pc.RenderComponentSystem,pc.CameraComponentSystem,pc.LightComponentSystem];
  app=new pc.AppBase(canvas);app.init(options);
  app.setCanvasFillMode(pc.FILLMODE_FILL_WINDOW);app.setCanvasResolution(pc.RESOLUTION_AUTO);
  window.addEventListener('resize',()=>app.resizeCanvas());
  app.scene.ambientLight=new pc.Color(0.16,0.18,0.23);
  camera=new pc.Entity('main camera');camera.addComponent('camera',{clearColor:new pc.Color(0.012,0.022,0.04),fov:48,farClip:350});camera.setPosition(0,34,48);app.root.addChild(camera);
  buildScene();inputSetup();bindUI();
  app.on('update',(dt:number)=>{
    if(paused)return;dt=Math.min(dt,0.04);elapsed+=dt;shotCooldown=Math.max(0,shotCooldown-dt);
    moveSelected(dt);updateAI(dt);updateBall(dt);updateCamera(dt);
    $('clock').textContent=new Date(elapsed*1000).toISOString().slice(14,19);
    if(mode==='penalty') $('controls-hint').textContent='DRAG TO AIM · SHOOT TO TAKE THE KICK · FIVE ATTEMPTS';
  });
  app.start();
}
start().catch(err=>{console.error(err);showToast('Graphics initialisation failed. Try a browser with WebGL2.');});
