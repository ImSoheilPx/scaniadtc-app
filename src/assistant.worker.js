import {createIndex,rank} from './search.mjs';

let index=[];
let model;
self.onmessage=({data})=>{
 try {
  if(data.type==='setup'){index=createIndex(data.faults,data.categories,data.language);model=data.model;return;}
  self.postMessage({id:data.id,results:rank(index,model,data.query)});
 }catch{
  self.postMessage({id:data.id,error:true});
 }
};
