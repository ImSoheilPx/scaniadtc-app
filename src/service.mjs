import {Capacitor,registerPlugin} from '@capacitor/core';

export const Native=registerPlugin('ScaniaDevice');
export const android=Capacitor.getPlatform()==='android';
export const portal=import.meta.env.VITE_API_ORIGIN || 'https://scania.pxcommunity.ir';
const apiRoot=import.meta.env.DEV && !android ? '/api' : portal+'/api';
export const releaseRepo='ImSoheilPx/scaniadtc-app';
export const releases='https://github.com/'+releaseRepo+'/releases/latest';

export async function request(path,{token,body,signal}={}) {
 let response;
 try {
  response=await fetch(apiRoot+path,{
   method:body===undefined?'GET':'POST',signal:signal??AbortSignal.timeout(30000),
   headers:{'X-Scania-Client':'android',...(token?{Authorization:'Bearer '+token}:{}),...(body===undefined?{}:{'Content-Type':'application/json'})},
   body:body===undefined?undefined:JSON.stringify(body)
  });
 } catch(error) {
  if(signal?.aborted) throw error;
  throw new Error('network');
 }
 if(!response.ok) {
  const err=await response.json().catch(()=>({}));
  throw new Error(err.error || 'network');
 }
 return response;
}
export async function json(path,options) { return (await request(path,options)).json(); }

let database;
function db() {
 if(!database) database=new Promise((resolve,reject)=>{
  const request=indexedDB.open('scaniadtc',1);
  request.onupgradeneeded=()=>request.result.createObjectStore('records');
  request.onsuccess=()=>resolve(request.result);
  request.onerror=()=>{database=undefined;reject(request.error);};
 });
 return database;
}
async function storage(method,key,value) {
 const database=await db();
 return new Promise((resolve,reject)=>{
  const tx=database.transaction('records',method==='get'?'readonly':'readwrite');
  const store=tx.objectStore('records');
  const request=method==='put'?store.put(value,key):method==='delete'?store.delete(key):store.get(key);
  tx.oncomplete=()=>resolve(request.result);
  tx.onabort=()=>reject(tx.error??new Error('storage'));
 });
}
export const read=(key)=>storage('get',key);
export const write=(key,value)=>storage('put',key,value);
export async function restoreSession() {
 if(android) {
  const {value}=await Native.readSession();
  return value?JSON.parse(value):null;
 }
 return read('dev-session');
}
export async function saveSession(session) {
 if(android) { await Native.saveSession({value:session?JSON.stringify(session):''});return; }
 if(session) await write('dev-session',session);
 else await storage('delete','dev-session');
}
export async function fetchAsset(path,manifest,field,token,onProgress,signal) {
 const asset=manifest[field];
 if(!Number.isSafeInteger(asset?.bytes)||asset.bytes<=0||asset.bytes>180*1024*1024||!/^\w{64}$/.test(asset.sha256))throw new Error('integrity');
 const response=await request(path+'?version='+encodeURIComponent(manifest.version),{token,signal});
 const chunks=new Uint8Array(asset.bytes);
 const reader=response.body.getReader();
 let received=0,last=-1;
 try {
  for(;;) {
   const {done,value}=await reader.read();
   if(done)break;
   if(received+value.length>chunks.length)throw new Error('integrity');
   chunks.set(value,received);received+=value.length;
   const percentage=Math.floor(received*100/chunks.length);
   if(percentage!==last){onProgress(percentage);last=percentage;}
  }
 } finally {
  if(received!==chunks.length)await reader.cancel().catch(()=>{});
  reader.releaseLock();
 }
 if(received!==chunks.length)throw new Error('integrity');
 const digest=await crypto.subtle.digest('SHA-256',chunks);
 const hex=Array.from(new Uint8Array(digest),byte=>byte.toString(16).padStart(2,'0')).join('');
 if(hex!==asset.sha256)throw new Error('integrity');
 const result=JSON.parse(new TextDecoder().decode(chunks));
 if(result.schema!==1)throw new Error('format');
 if(field==='catalog'&&(!Array.isArray(result.faults)||result.faults.length!==manifest.faultCount||!Array.isArray(result.categories)))throw new Error('format');
 if(field==='model'&&(result.catalog!==manifest.version||!result.idf||!result.weights))throw new Error('format');
 return result;
}
export async function checkRelease() {
 if(!android)return null;
 const app=await Native.appInfo();
 const response=await fetch('https://api.github.com/repos/'+releaseRepo+'/releases/latest',{signal:AbortSignal.timeout(12000)});
 if(!response.ok)throw new Error('release_error');
 const release=await response.json();
 const match=/^v(\d+)\.(\d+)\.(\d+)$/.exec(release.tag_name);
 if(!match)return null;
 const [,major,minor,patch]=match.map(Number);
 if(minor>999||patch>999||major>2000)return null;
 const code=major*1000000+minor*1000+patch;
 if(code<=app.versionCode)return null;
 const apk=release.assets.find(asset=>asset.name==='scaniadtc-'+release.tag_name+'.apk');
 if(!apk||!/^sha256:[a-f0-9]{64}$/.test(apk.digest??''))throw new Error('release_error');
 return {version:release.tag_name,versionCode:code,url:apk.browser_download_url,sha:apk.digest.slice(7),size:apk.size};
}
