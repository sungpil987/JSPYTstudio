const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const elements=new Map(),el=id=>{
 if(!elements.has(id))elements.set(id,{textContent:'',value:0,disabled:false,showModal(){this.open=true},addEventListener(){}});
 return elements.get(id);
};
let requests=[],saves=0,allowSave=true;
const c={$:el,p:{scenes:[
 {type:6,caption:'도시',image:'',clip:'',blank:false},
 {type:6,caption:'병원',image:'old',clip:'',blank:false},
 {type:6,caption:'빈 화면',image:'',clip:'',blank:true},
 {type:3,caption:'제목',image:'',clip:'',blank:false}]},s:3,
 productionBusy:false,running:false,dirty:false,esc:String,
 hintFor:x=>({query:x.caption}),narrationTerms:()=>[],setTimeout:()=>{},
 phone:{hasNightmareToken:()=>true,generateNightmareImage:(id,prompt)=>requests.push({id,prompt}),cancelNightmare(){}},
 confirm:()=>true,stopPlay(){},refresh(){},toast(){},persist(){saves++;if(allowSave)c.dirty=false;}};
vm.createContext(c);vm.runInContext(fs.readFileSync('assets/nightmare-images.js','utf8'),c);
assert.deepEqual(Array.from(c.nightmareTargets(true),t=>t.i),[0]);
assert.deepEqual(Array.from(c.nightmareTargets(false),t=>t.i),[3]);
c.startNightmareImages(true);assert.equal(requests.length,1);
c.nightmareImageResult(requests[0].id,{image:'data:image/jpeg;base64,AA=='},'');
assert.equal(c.p.scenes[0].image,'data:image/jpeg;base64,AA==');
assert.equal(c.p.scenes[1].image,'old');
c.nextNightmareImage();assert.equal(c.productionBusy,false);
c.startNightmareImages(false);allowSave=false;
c.nightmareImageResult(requests[1].id,{image:'data:image/jpeg;base64,BB=='},'');
assert.equal(c.p.scenes[3].type,3);assert.equal(c.p.scenes[3].image,'');
assert.ok(saves>=3);assert.equal(c.productionBusy,false);
console.log('Nightmare image integration passed');
