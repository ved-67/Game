const form=document.getElementById("registrationForm");
const formPanel=document.getElementById("formPanel");
const resultPanel=document.getElementById("resultPanel");
function makeApplicationId(){const date=new Date().toISOString().slice(0,10).replaceAll("-","");const random=Math.random().toString(36).slice(2,7).toUpperCase();return `SR-${date}-${random}`;}
form.addEventListener("submit",event=>{event.preventDefault();if(!form.reportValidity())return;
const name=document.getElementById("studentName").value.trim();
const address=document.getElementById("address").value.trim();
const roll=document.getElementById("rollNumber").value.trim();
if(!name||!address||!roll)return;
document.getElementById("printName").textContent=name;
document.getElementById("printAddress").textContent=address;
document.getElementById("printRoll").textContent=roll;
document.getElementById("printDate").textContent=new Date().toLocaleDateString("en-IN",{day:"2-digit",month:"long",year:"numeric"});
document.getElementById("printApplicationId").textContent=makeApplicationId();
formPanel.classList.add("hidden");resultPanel.classList.remove("hidden");window.scrollTo({top:0,behavior:"smooth"});});
document.getElementById("printButton").addEventListener("click",()=>window.print());
document.getElementById("editButton").addEventListener("click",()=>{resultPanel.classList.add("hidden");formPanel.classList.remove("hidden");window.scrollTo({top:0,behavior:"smooth"});});