const form=document.getElementById("registrationForm");
const classLevel=document.getElementById("classLevel");
const subjectList=document.getElementById("subjectList");
const subjectCounter=document.getElementById("subjectCounter");
const subjectError=document.getElementById("subjectError");
const subjectNotice=document.getElementById("subjectNotice");
const SUBJECTS={
 "10":[
  ["201","Hindi","Language"],["202","English","Language"],["204","Marathi","Language"],["206","Urdu","Language"],["209","Sanskrit","Language"],
  ["211","Mathematics","Other"],["212","Science","Other"],["213","Social Science","Other"],["214","Economics","Other"],["215","Business Studies (Commerce)","Other"],["216","Home Science","Other"]
 ],
 "12":[
  ["301","Hindi","Language"],["302","English","Language"],["311","Mathematics","Other"],["312","Physics","Other"],["313","Chemistry","Other"],["314","Biology","Other"],["315","History","Other"],["316","Geography","Other"],["317","Political Science","Other"],["318","Economics","Other"],["319","Business Studies (Commerce)","Other"],["320","Accountancy","Other"],["321","Home Science","Other"]
 ]
};
function selectedSubjects(){return [...subjectList.querySelectorAll('input[type="checkbox"]:checked')];}
function refreshSubjectCount(){
 const chosen=selectedSubjects();subjectCounter.textContent=chosen.length+" / 5 selected";
 subjectError.textContent="";
 subjectList.querySelectorAll('input[type="checkbox"]').forEach(box=>{box.disabled=chosen.length>=5&&!box.checked;});
}
function loadSubjects(){
 subjectList.replaceChildren();subjectError.textContent="";
 const list=SUBJECTS[classLevel.value];
 subjectCounter.textContent="0 / 5 selected";
 if(!list){subjectNotice.hidden=false;subjectNotice.textContent="Select your class first to load its subject list.";return;}
 subjectNotice.hidden=true;
 list.forEach(([code,name,type])=>{
  const label=document.createElement("label");label.className="subject-option";
  const input=document.createElement("input");input.type="checkbox";input.name="subjects";input.value=code;input.dataset.name=name;input.dataset.type=type;
  input.addEventListener("change",refreshSubjectCount);
  const textWrap=document.createElement("span");const strong=document.createElement("strong");strong.textContent=name;
  const small=document.createElement("small");small.textContent="Code "+code+(type==="Language"?" · Language":"");
  textWrap.append(strong,small);label.append(input,textWrap);subjectList.append(label);
 });
 refreshSubjectCount();
}
classLevel.addEventListener("change",loadSubjects);
function makeApplicationId(){const date=new Date().toISOString().slice(0,10).replaceAll("-","");const random=Math.random().toString(36).slice(2,7).toUpperCase();return "CGSOS-"+date+"-"+random;}
function value(id){const el=document.getElementById(id);return el?el.value.trim():"";}
function prettyDate(raw){if(!raw)return "Not provided";const d=new Date(raw+"T00:00:00");return d.toLocaleDateString("en-IN",{day:"2-digit",month:"long",year:"numeric"});}
function addPrintItems(targetId,items){
 const target=document.getElementById(targetId);target.replaceChildren();
 items.forEach(([label,val])=>{const item=document.createElement("div");item.className="print-item";const b=document.createElement("b");b.textContent=label;const span=document.createElement("span");span.textContent=val||"—";item.append(b,span);target.append(item);});
}
function validateSubjects(){
 const chosen=selectedSubjects();const languages=chosen.filter(x=>x.dataset.type==="Language").length;
 if(chosen.length!==5){subjectError.textContent="Please select exactly five subjects. Currently selected: "+chosen.length+".";return false;}
 if(languages<1||languages>2){subjectError.textContent="Select at least one language and no more than two languages.";return false;}
 subjectError.textContent="";return true;
}
form.addEventListener("submit",event=>{
 event.preventDefault();
 if(!form.reportValidity())return;
 if(!validateSubjects()){document.querySelector(".subject-head").scrollIntoView({behavior:"smooth",block:"center"});return;}
 const chosen=selectedSubjects().map((el,i)=>({code:el.value,name:el.dataset.name,order:i+1}));
 const id=makeApplicationId();document.getElementById("p-appid").textContent=id;
 document.getElementById("p-meta").textContent="Class "+classLevel.value+" · "+value("session")+" · "+value("medium")+" medium · "+value("examType")+" · Generated "+new Date().toLocaleDateString("en-IN");
 addPrintItems("p-personal",[
 ["Student name",value("studentName")],["Date of birth",prettyDate(value("dob"))],["Gender",value("gender")],["Category",value("category")],
 ["Father / guardian",value("fatherName")],["Mother",value("motherName")],["Mobile",value("mobile")],["Email",value("email")]
 ]);
 addPrintItems("p-address",[["Full address",value("address")],["Village / town",value("village")],["District",value("district")],["State",value("state")],["PIN code",value("pincode")]]);
 addPrintItems("p-education",[["Last school",value("previousSchool")],["Previous board",value("previousBoard")],["Last class / passing year",value("previousYear")],["Previous roll / enrollment no.",value("previousRoll")]]);
 const pSubjects=document.getElementById("p-subjects");pSubjects.replaceChildren();
 chosen.forEach(s=>{const item=document.createElement("div");item.className="print-subject";const strong=document.createElement("strong");strong.textContent=s.code;const span=document.createElement("span");span.textContent=s.name;item.append(strong,span);pSubjects.append(item);});
 addPrintItems("p-centre",[["Preferred district",value("centreDistrict")],["Preferred centre",value("centreName")]]);
 addPrintItems("p-payment",[["Amount declared paid","₹ "+value("feeAmount")],["Payment date",prettyDate(value("paymentDate"))],["UPI reference ID",value("paymentReference")],["Status","Student-confirmed · verification pending"]]);
 document.getElementById("p-generated").textContent="Generated "+new Date().toLocaleString("en-IN");
 document.getElementById("formPanel").classList.add("hidden");
 document.getElementById("resultPanel").classList.remove("hidden");
 window.scrollTo({top:0,behavior:"smooth"});
});
document.getElementById("printButton").addEventListener("click",()=>window.print());
document.getElementById("editButton").addEventListener("click",()=>{
 document.getElementById("resultPanel").classList.add("hidden");document.getElementById("formPanel").classList.remove("hidden");window.scrollTo({top:0,behavior:"smooth"});
});
