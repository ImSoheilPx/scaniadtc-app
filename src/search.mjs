const faDigits='۰۱۲۳۴۵۶۷۸۹',arDigits='٠١٢٣٤٥٦٧٨٩';
export const normalize=(text='')=>text.toLowerCase().replace(/[۰-۹٠-٩]/g,d=>String(Math.max(faDigits.indexOf(d),arDigits.indexOf(d))))
 .replace(/[يى]/g,'ی').replace(/ك/g,'ک').replace(/ё/g,'е').replace(/[\u200c\u200d]/g,' ').replace(/ـ/g,'').replace(/[\u064b-\u065f]/g,'').trim();
const terms=value=>normalize(value).match(/[\p{L}\p{N}]+/gu)??[];
const stop=new Set('a an of and from in on for at to is are my with what issue problem error fault code scania truck the و در را یا که از یک برای به روی مشکل خطا کد کامیون اسکانیا می است не на и с или в у по для как ошибка код скания это'.split(' '));
const synonymGroups=[
 ['CAN','کان','шина'],['fuel','سوخت','топливо','топлива','топливный'],
 ['pressure','فشار','давление','давления'],['sensor','سنسور','حسگر','датчик','датчика'],
 ['wiring','harness','سیم','دسته‌سیم','жгут','проводка','проводов'],
 ['temperature','دما','температура','температуры'],
 ['brake','brakes','ترمز','тормоз','тормозной','тормоза'],
 ['turbo','boost','توربو','بوست','наддув','наддува'],
 ['injector','انژکتور','форсунка','форсунки'],
 ['gearbox','transmission','گیربکس','коробка','коробкой'],
 ['voltage','ولتاژ','напряжение','напряжения'],
 ['coolant','خنک','антифриз','охлаждающей'],
 ['no communication','قطع ارتباط','нет связи']
];
const aliases=new Map();
for(const group of synonymGroups){
 const forms=[...new Set(group.flatMap(terms).filter(term=>!stop.has(term)))];
 for(const form of forms) aliases.set(form,forms);
}
export function normalizeCodeQuery(value) {
 return normalize(value).replace(/([a-z])(?=[0-9])/g,'$1 ').replace(/\s+/g,' ');
}
export function catalogFilter(fault,system,query,lang) {
 const words=normalizeCodeQuery(query).split(' ').filter(Boolean);
 if(!words.length)return true;
 const copy=normalize([system,fault.code,fault.title,fault.text[lang],fault.text.ru].join(' '));
 return words.every(word=>copy.includes(word));
}
export function createIndex(faults,categories,lang) {
 const systems=new Map(categories.map(c=>[c.id,c.system]));
 return faults.map(fault=>{
  const histogram=Object.create(null);
  const local=terms(fault.text[lang]??fault.text.ru);
  const all=terms(Object.values(fault.text).join(' '));
  for(const word of all)if(!stop.has(word))histogram[word]=(histogram[word]??0)+1;
  for(const word of local)if(!stop.has(word))histogram[word]=(histogram[word]??0)+1;
  return {id:fault.id,category:fault.category,system:normalize(systems.get(fault.category)),code:normalize(fault.code),tf:histogram,length:all.length+local.length};
 });
}
export function rank(index,model,query,limit=8) {
 const words=[...new Set(terms(normalizeCodeQuery(query)).filter(word=>!stop.has(word)))].slice(0,30);
 if(!words.length||!index.length)return [];
 const average=Math.max(1,index.reduce((n,entry)=>n+entry.length,0)/index.length);
 const numericCodes=new Set(normalizeCodeQuery(query).match(/\b\d+[a-z]?(?:[./-]\d+[a-z]?)*\b/g)??[]);
 const knownSystems=new Set(index.map(entry=>entry.system));
 const explicit=words.filter(word=>knownSystems.has(word));
 const results=[];
 for(const entry of index) {
  if(explicit.length&&!explicit.includes(entry.system))continue;
  const exact=numericCodes.has(entry.code);
  let score=0,matched=0,evidence=0;
  for(const word of words){
   const forms=aliases.get(word)??[word];
   let best=0;
   for(const form of forms){
    const freq=entry.tf[form]??0;
    if(!freq)continue;
    const similarity=form===word?1:0.6;
    const idf=Object.hasOwn(model.idf,form)?model.idf[form]:1.2;
    const lexical=idf*2.2*freq/(freq+1.2*(0.25+0.75*entry.length/average));
    best=Math.max(best,similarity*lexical);
   }
   if(best>0){score+=best;matched++;}
   const weights=model.weights[entry.category];
   if(weights&&Object.hasOwn(weights,word))evidence+=weights[word];
  }
  if(exact || matched>0)results.push({id:entry.id,matched,exact,score:(exact?100:0)+score+Math.min(evidence,4)*0.45});
 }
 return results.sort((a,b)=>b.score-a.score||b.matched-a.matched).slice(0,limit);
}
