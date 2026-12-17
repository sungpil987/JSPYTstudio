// Narration-aware stock media search.
const visualTerms=[
 ['신호등','traffic lights intersection'],['교차로','urban road intersection'],['지하철','subway train platform'],
 ['전철','commuter train station'],['엘리베이터','elevator doors'],['승강기','elevator doors'],
 ['병원','hospital medical ward'],['응급실','hospital emergency room'],['수술실','hospital operating room'],
 ['발전기','industrial generator'],['발전소','power station'],['송전탑','electric transmission towers'],
 ['전력망','electric power grid'],['정전','dark city blackout'],['전기가 끊','dark city blackout'],
 ['휴대폰','smartphone screen'],['기지국','cell tower'],['통신망','telecommunication infrastructure'],
 ['카드','payment terminal'],['현금인출기','ATM machine'],['냉장고','refrigerator food'],
 ['냉장','refrigerated food'],['냉동','frozen food freezer'],['마트','supermarket shelves'],
 ['유제품','dairy milk products'],['수도꼭지','running water faucet'],['정수','water treatment plant'],
 ['하수','wastewater treatment plant'],['수압','water pipes plumbing'],['수도','water supply pipes'],
 ['물탱크','rooftop water tank'],['주유소','gas station fuel pumps'],['연료','fuel tanker truck'],
 ['폭염','summer heat city sunlight'],['여름','summer city heat'],['겨울','snowy winter city'],
 ['태양광','rooftop solar panels'],['배터리','battery energy storage'],['관제실','electric grid control room'],
 ['공장','industrial factory assembly line'],['항구','shipping container port'],['물류','warehouse logistics'],
 ['대피','emergency shelter volunteers'],['배급','food water distribution'],['손전등','flashlight dark room'],
 ['도시','city skyline streets'],['아파트','apartment buildings'],['출근길','morning commute pedestrians'],
 ['숲','forest landscape'],['산불','wildfire forest'],['바다','ocean waves'],['지진','earthquake damaged buildings'],
 ['화산','volcano eruption'],['우주','outer space stars'],['지구','planet earth from space'],
 ['위성','satellite orbit earth'],['행성','planet in space'],['달 표면','moon surface landscape'],
 ['공룡','prehistoric dinosaur illustration'],['고대','ancient ruins'],['유적','archaeological ruins'],
 ['사막','desert dunes'],['빙하','glacier ice landscape'],['비행기','airplane airport runway'],
 ['공항','airport terminal'],['자동차','cars road traffic'],['다리','bridge landscape'],
 ['학교','school classroom'],['책','open book pages'],['컴퓨터','computer monitor'],
 ['로봇','industrial robot'],['인공지능','artificial intelligence computer'],['해저','underwater ocean floor'],
 ['지하','underground tunnel'],['터널','road tunnel'],['홍수','flooded city streets']
];
const visualStop=new Set('the a an of in on at to and or from with for is city cinematic realistic documentary footage wide aerial scene video image night day'.split(' '));
function narrationTerms(text){
 let s=String(text||''),matches=[];
 for(let [ko,en] of visualTerms){let i=s.indexOf(ko);if(i>=0)matches.push({ko,en,i});}
 // Prefer specific expressions and suppress overlapping shorter matches.
 matches.sort((a,b)=>b.ko.length-a.ko.length||a.i-b.i);
 let used=[],out=[];
 for(let m of matches){if(used.some(u=>m.i<u.i+u.ko.length&&u.i<m.i+m.ko.length))continue;used.push(m);out.push(m);}
 return out.sort((a,b)=>a.i-b.i).slice(0,3);
}
function visualWords(s){return [...new Set(String(s||'').toLowerCase().match(/[a-z]{3,}/g)||[])].filter(w=>!visualStop.has(w));}
function hintFor(x,i){
 let base=baseHintFor(x,i);
 if(x.searchHint)return base;
 // Curated project hints take precedence when a group has an explicit plan.
 let explicit=(p.searchHints||[]).some(h=>h.scene===i+1||(!h.scene&&h.group&&h.group===x.visualGroup));
 let terms=narrationTerms(x.say||x.caption);
 if(explicit){
  let hintWords=new Set(visualWords(base.query));
  let related=terms.some(t=>visualWords(t.en).some(w=>hintWords.has(w)));
  if(!terms.length||related)return base;
  return {...base,query:terms.slice(0,2).map(t=>t.en).join(' ').slice(0,160),kind:'video'};
 }
 return terms.length?{...base,query:terms.slice(0,2).map(t=>t.en).join(' ').slice(0,160),kind:'video'}:base;
}
function candidateScore(item,hint){
 let words=visualWords(hint.query),label=String(item.label||'').toLowerCase(),tokens=new Set(visualWords(label));
 return words.reduce((n,w)=>n+(tokens.has(w)?2:0),0)+(item.kind==='video'?2:0);
}
