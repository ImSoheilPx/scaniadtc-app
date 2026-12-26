import React,{useEffect,useMemo,useRef,useState} from 'react';
import {createRoot} from 'react-dom/client';
import {App as AndroidApp} from '@capacitor/app';
import {Activity,ArrowDownToLine,ArrowLeft,ArrowRight,ArrowUpRight,Bookmark,BookOpen,Check,Cpu,Database,Globe,History,Search,Settings,ShieldCheck,Truck,Wifi,WifiOff,X} from 'lucide-react';
import '@fontsource-variable/vazirmatn';
import {copy,languages,region} from './i18n.mjs';
import {catalogFilter} from './search.mjs';
import {android,checkRelease,fetchAsset,json,Native,portal,read,releaseRepo,releases,request,restoreSession,saveSession,write} from './service.mjs';
import './style.css';

const defaultNotes={saved:[],history:[],notes:{}};
const valid=(s)=>s?.account?.accessUntil && Date.now()<Date.parse(s.account.accessUntil);
const title=(fault,lang)=>(fault.text[lang]??fault.text.ru).split('\n')[0].slice(0,175);
const initialLanguage=()=>languages[localStorage.getItem('language')]?localStorage.getItem('language'):'fa';
const fileKey=id=>'catalog:'+id;
const modelKey=id=>'model:'+id;
const notesKey=id=>'notes:'+id;
const views=['catalog','categories','assistant','saved','settings'];

function App() {
 const [lang,setLang]=useState(initialLanguage),[loading,setLoading]=useState(true),[session,setSession]=useState(null);
 const [online,setOnline]=useState(navigator.onLine),[clock,setClock]=useState(Date.now);
 const [catalog,setCatalog]=useState(null),[model,setModel]=useState(null),[notes,setNotes]=useState(defaultNotes);
 const [tab,setTab]=useState('catalog'),[category,setCategory]=useState(''),[query,setQuery]=useState(''),[visible,setVisible]=useState(40);
 const [fault,setFault]=useState(null),[error,setError]=useState(''),[message,setMessage]=useState(''),[transfer,setTransfer]=useState(null);
 const [available,setAvailable]=useState(null),[update,setUpdate]=useState(null),[updateBusy,setUpdateBusy]=useState(false),[version,setVersion]=useState('');
 const current=useRef(null),operation=useRef(null),checking=useRef(false),notesRef=useRef(defaultNotes),releaseChecked=useRef(false);
 const t=useMemo(()=>copy(lang),[lang]);
 const number=(n)=>new Intl.NumberFormat(region(lang)).format(n);
 const date=value=>new Intl.DateTimeFormat(region(lang),{dateStyle:'long',timeZone:'Asia/Tehran'}).format(new Date(value));
 const active=!!session?.account.accessUntil&&clock<Date.parse(session.account.accessUntil);
 const localModel=model?.catalog===catalog?.manifest.version?model:null;
 const byCategory=useMemo(()=>new Map(catalog?.data.categories.map(item=>[item.id,item])??[]),[catalog]);
 const byID=useMemo(()=>new Map(catalog?.data.faults.map(item=>[item.id,item])??[]),[catalog]);
 const matches=useMemo(()=>catalog?.data.faults.filter(item=>(!category||item.category===category)&&catalogFilter(item,byCategory.get(item.category)?.system,query,lang))??[],[catalog,byCategory,category,query,lang]);
 useEffect(()=>{document.documentElement.dir=lang==='fa'?'rtl':'ltr';document.documentElement.lang=lang;localStorage.setItem('language',lang);},[lang]);
 useEffect(()=>{
  let alive=true;
  const connection=()=>{setOnline(navigator.onLine);setClock(Date.now());if(navigator.onLine&&current.current)validate(current.current);};
  const resume=()=>{if(document.visibilityState==='visible')connection();};
  window.addEventListener('online',connection);window.addEventListener('offline',connection);document.addEventListener('visibilitychange',resume);
  const tick=setInterval(()=>setClock(Date.now()),30000);
  restoreSession().then(async value=>{
   if(value&&alive){await enter(value,false);if(alive&&navigator.onLine)validate(value);}
  }).catch(()=>{if(alive)setError('storage');}).finally(()=>{if(alive)setLoading(false);});
  if(android)Native.appInfo().then(info=>{if(alive)setVersion(info.versionName);}).catch(()=>{});
  return ()=>{alive=false;clearInterval(tick);window.removeEventListener('online',connection);window.removeEventListener('offline',connection);document.removeEventListener('visibilitychange',resume);operation.current?.abort();};
 },[]);
 useEffect(()=>{
  if(!android)return;
  const listener=AndroidApp.addListener('backButton',()=>{
   if(fault){setFault(null);return;}
   if(tab!=='catalog'){setTab('catalog');return;}
   AndroidApp.exitApp();
  });
  return ()=>{listener.then(handle=>handle.remove());};
 },[fault,tab]);
 useEffect(()=>{
  if(session&&online&&android&&!releaseChecked.current){
   releaseChecked.current=true;
   checkRelease().then(found=>{if(found)setUpdate(found);}).catch(()=>{});
  }
 },[session,online]);
 async function enter(value,persist=true){
  if(persist)await saveSession(value);
  current.current=value;setSession(value);setClock(Date.now());
  const id=value.account.id;
  const [stored,learned,workspace]=await Promise.all([read(fileKey(id)),read(modelKey(id)),read(notesKey(id))]);
  if(current.current?.token!==value.token)return;
  setCatalog(stored??null);setModel(learned??null);notesRef.current=workspace??defaultNotes;setNotes(notesRef.current);
 }
 async function validate(s) {
  try {
   const {account}=await json('/account',{token:s.token});
   if(current.current?.token!==s.token)return;
   const fresh={...s,account};
   await saveSession(fresh);
   if(current.current?.token!==s.token)return;
   current.current=fresh;setSession(fresh);setClock(Date.now());
  } catch(e) {
   if(e.message==='login_required'&&current.current?.token===s.token)await leave(false);
  }
 }
 async function leave(notify=true) {
  const prior=current.current;
  current.current=null;operation.current?.abort();checking.current=false;
  await saveSession(null).catch(()=>setError('storage'));
  setSession(null);setCatalog(null);setModel(null);setNotes(defaultNotes);notesRef.current=defaultNotes;setFault(null);
  setTab('catalog');setQuery('');setCategory('');setAvailable(null);setUpdate(null);setTransfer(null);setMessage('');
  if(notify&&prior&&navigator.onLine)request('/auth/logout',{token:prior.token,body:{}}).catch(()=>{});
 }
 function navigate(next){setFault(null);setTab(next);window.scrollTo(0,0);}
 async function getManifest(s,signal) { return json('/catalog/manifest',{token:s.token,signal}); }
 async function download(kind,manifest=null){
  const s=current.current;
  if(!s||operation.current)return;
  if(!valid(s)){setError('subscription_required');return;}
  const controller=new AbortController();
  operation.current=controller;setError('');setMessage('');setTransfer({kind,percent:0});
  const timed=setTimeout(()=>controller.abort(),300000);
  try {
   const info=manifest??await getManifest(s,controller.signal);
   if(kind==='model'&&info.version!==catalog?.manifest.version)throw new Error('modelOld');
   const data=await fetchAsset(kind==='model'?'/model/download':'/catalog/download',info,kind,s.token,
    percent=>setTransfer({kind,percent}),controller.signal);
   if(current.current?.token!==s.token)return;
   if(kind==='catalog'){
    const pack={manifest:info,data};
    await write(fileKey(s.account.id),pack);
    if(current.current?.token!==s.token)return;
    setCatalog(pack);setAvailable(null);
   }else{
    await write(modelKey(s.account.id),data);
    if(current.current?.token!==s.token)return;
    setModel(data);setMessage('modelReady');
   }
  } catch(e) {
   if(current.current?.token===s.token){if(e.message==='login_required')await leave(false);else setError(e.name==='AbortError'?'network':e.message);}
  } finally {
   clearTimeout(timed);
   if(operation.current===controller){operation.current=null;setTransfer(null);}
  }
 }
 async function checkCatalog(){
  const s=current.current;
  if(!s||checking.current||operation.current)return;
  checking.current=true;
  setError('');setMessage('');
  try{
   const info=await getManifest(s);
   if(current.current?.token!==s.token)return;
   if(info.version===catalog?.manifest.version){setAvailable(null);setMessage('syncDone');}
   else setAvailable(info);
  }catch(e){if(current.current?.token===s.token){if(e.message==='login_required')await leave(false);else setError(e.message);}}
  finally{checking.current=false;}
 }
 function storeNotes(value){
  const id=current.current?.account.id;
  if(!id)return;
  notesRef.current=value;setNotes(value);write(notesKey(id),value).catch(()=>setError('storage'));
 }
 function show(item){
  if(!item||!active)return;
  const before=notesRef.current;
  storeNotes({...before,history:[item.id,...before.history.filter(id=>id!==item.id)].slice(0,40)});
  setFault(item);
 }
 function mark(item){
  const before=notesRef.current;
  const saved=before.saved.includes(item.id)?before.saved.filter(id=>id!==item.id):[item.id,...before.saved];
  storeNotes({...before,saved});
 }
 async function checkAPK(){
  setError('');setMessage('');setUpdateBusy(true);
  try { const found=await checkRelease();setUpdate(found);if(!found)setMessage('current'); }
  catch{setError('release_error');}finally{setUpdateBusy(false);}
 }
 async function install(){
  if(!update||updateBusy)return;
  setUpdateBusy(true);setError('');setMessage('');setTransfer({kind:'apk',percent:0});
  let subscription;
  try {
   subscription=await Native.addListener('apkProgress',({percent})=>setTransfer({kind:'apk',percent}));
   const {state}=await Native.installUpdate(update);
   setMessage(state==='permission'?'updatePerm':'installReady');
  }catch{setError('update_failed');}
  finally{await subscription?.remove();setUpdateBusy(false);setTransfer(null);}
 }
 const status=(error&&(t[error]??t.network))||(message&&t[message]);
 if(loading)return <div className="loading"><Activity size={28}/><p>{t.loading}</p></div>;
 if(!session)return <Auth {...{lang,setLang,t,error,setError}} onSuccess={async value=>{try{await enter(value);}catch{setError('storage');}}}/>;
 const transferView=transfer&&<div className="transfer" role="status"><span>{t.downloading}</span><progress max="100" value={transfer.percent}/><strong>{number(transfer.percent)}%</strong></div>;
 const canDownload=online&&!transfer;
 const systemName=item=>item.name[lang]??item.name.ru;
 const card=item=><FaultCard key={item.id} {...{item,lang,t}} system={byCategory.get(item.category)?.system} saved={notes.saved.includes(item.id)} open={()=>show(item)}/>;
 return <div className="app">
  <header className="app-head"><div className="brand"><span className="logo"><Activity size={22}/></span><b dir="ltr">Scania <em>DTC</em></b></div>
  <span className="connection">{online?<Wifi size={16}/>:<WifiOff size={16}/>} {t[online?'online':'offline']}</span></header>
  <main>
   {status&&<div className={'notice '+(error?'error':'success')} role={error?'alert':'status'}><span>{status}</span><button className="icon-btn" aria-label={t.close} onClick={()=>{setError('');setMessage('');}}><X size={16}/></button></div>}
   {update&&<section className="panel update"><div><strong>{t.updateAvailable} <bdi>{update.version}</bdi></strong><p>{t.updateHelp}</p></div><div className="action-row"><button className="button primary compact" onClick={install} disabled={updateBusy||!!transfer}>{t.downloadUpdate}</button><button className="button secondary compact" onClick={()=>setUpdate(null)} disabled={updateBusy}>{t.later}</button></div></section>}
   {transferView}
   {!active&&tab!=='settings'?<section className="panel welcome"><span className="tile"><ShieldCheck size={26}/></span><h1>{t.expired}</h1><p>{t.subscription_required}</p><a className="button primary" href={portal+'/plans'} target="_blank" rel="noreferrer">{t.renew}<ArrowUpRight size={17}/></a></section>:
    !catalog&&tab!=='settings'?<section className="panel welcome"><span className="tile"><Database size={26}/></span><h1>{t.downloadTitle}</h1><p>{t.downloadHelp}</p>
    <button className="button primary" onClick={()=>download('catalog')} disabled={!canDownload}><ArrowDownToLine size={19}/>{t.download}</button></section>:
    tab==='catalog'?<>
     <section className="overview panel"><div><h1>{t.homeTitle}</h1><p>{number(catalog.data.faults.length)} {t.results} · {number(catalog.data.categories.length)} {t.categories}</p></div><span className="tile"><Truck size={24}/></span></section>
     <label className="search"><Search size={20}/><input aria-label={t.search} placeholder={t.search} value={query} onChange={e=>{setQuery(e.target.value);setVisible(40);}}/></label>
     <select className="system-select" aria-label={t.categories} value={category} onChange={e=>{setCategory(e.target.value);setVisible(40);}}>
      <option value="">{t.any}</option>{catalog.data.categories.map(item=><option key={item.id} value={item.id}>{item.system} · {systemName(item)}</option>)}
     </select>
     <p className="count">{number(matches.length)} {t.results}</p>
     {matches.length===0&&<p className="notice">{t.noMatches}</p>}
     <div className="cards">{matches.slice(0,visible).map(card)}</div>{visible<matches.length&&<button className="button secondary more" onClick={()=>setVisible(visible+40)}>{t.more}</button>}
    </>:tab==='categories'?<><h1>{t.categories}</h1><div className="cards">{catalog.data.categories.map(item=><button key={item.id} className="panel category" onClick={()=>{setCategory(item.id);setQuery('');setVisible(40);navigate('catalog');}}>
     <span className="tile"><Cpu size={21}/></span><span><b dir="ltr">{item.system}</b><small>{systemName(item)}</small></span><span className="counter">{number(item.count)}</span>
    </button>)}</div></>:tab==='assistant'?<Assistant {...{t,lang,catalog,card}} model={localModel} canDownload={canDownload} onDownload={()=>download('model')} find={id=>byID.get(id)}/>:
    tab==='saved'?<><h1>{t.saved}</h1>{notes.saved.some(id=>byID.has(id))?<div className="cards">{notes.saved.flatMap(id=>byID.has(id)?[card(byID.get(id))]:[])}</div>:<p className="notice">{t.noSaved}</p>}<h2 className="subhead"><History size={21}/>{t.recent}</h2>
     {notes.history.some(id=>byID.has(id))?<div className="cards">{notes.history.slice(0,16).flatMap(id=>byID.has(id)?[card(byID.get(id))]:[])}</div>:<p className="notice">{t.noRecent}</p>}</>:
    <><h1>{t.preferences}</h1>
     <section className="panel setting"><h2><Globe size={20}/>{t.lang}</h2><Language {...{lang,setLang,t}}/></section>
     <section className="panel setting"><h2><ShieldCheck size={20}/>{t.subscription}</h2><bdi>{session.account.email}</bdi><p>{t.expiry} {date(session.account.accessUntil)}</p>
      <a className="button secondary compact" href={portal+'/dashboard'} target="_blank" rel="noreferrer">{t.manage}<ArrowUpRight size={16}/></a></section>
     <section className="panel setting"><h2><Database size={20}/>{t.sync}</h2><p>{t.syncHelp}</p>
      {active&&<button className="button secondary compact" disabled={!canDownload} onClick={checkCatalog}>{t.refresh}</button>}
      {available&&<div className="available"><p>{t.size} {number(Math.ceil(available.catalog.downloadBytes/1024/1024*10)/10)} {t.mb}</p><button className="button primary compact" disabled={!canDownload} onClick={()=>download('catalog',available)}>{t.download}</button></div>}
     </section>
     <section className="panel setting"><h2><Cpu size={20}/>{t.model}</h2><p>{localModel?t.modelReady:model?t.modelOld:t.modelHelp}</p>
      {active&&catalog&&!localModel&&<button className="button secondary compact" disabled={!canDownload} onClick={()=>download('model')}>{t.modelDownload}</button>}</section>
     <section className="panel setting"><h2><ArrowDownToLine size={20}/>{t.updates} <bdi>{version}</bdi></h2>
      {android?<button className="button secondary compact" disabled={updateBusy||!online||!!transfer} onClick={checkAPK}>{t.checkUpdate}</button>:<a href={releases} className="button secondary compact">{t.updates}</a>}</section>
     <button className="button secondary" onClick={()=>leave()} disabled={updateBusy}>{t.logout}</button>
    </>}
  </main>
  <nav className="bottom" aria-label={t.preferences}>{views.map((view,i)=>{
   const Icon=[BookOpen,Cpu,Activity,Bookmark,Settings][i];return <button key={view} aria-current={tab===view?'page':undefined} onClick={()=>navigate(view)}><Icon size={21}/><span>{t[view]}</span></button>;
  })}</nav>
  {fault&&active&&<Details key={fault.id} {...{fault,t,lang,setLang}} system={byCategory.get(fault.category)?.system} saved={notes.saved.includes(fault.id)}
   note={notes.notes[fault.id]??''} onClose={()=>setFault(null)} onBookmark={()=>mark(fault)} onNote={value=>{const before=notesRef.current;storeNotes({...before,notes:{...before.notes,[fault.id]:value}});setMessage('noteSaved');}}
   onCopy={()=>navigator.clipboard.writeText((byCategory.get(fault.category)?.system??'')+' '+fault.code).catch(()=>setError('storage'))}/>}
 </div>;
}
function Language({lang,setLang,t}){
 return <label className="language"><Globe size={17}/><select aria-label={t.lang} value={lang} onChange={e=>setLang(e.target.value)}>{Object.entries(languages).map(([id,name])=><option key={id} value={id}>{name}</option>)}</select></label>;
}
function Auth({lang,setLang,t,error,setError,onSuccess}){
 const [register,setRegister]=useState(false),[pending,setPending]=useState(false);
 async function submit(e){
  e.preventDefault();setError('');setPending(true);
  const body=Object.fromEntries(new FormData(e.currentTarget));
  try{await onSuccess(await json('/auth/'+(register?'register':'login'),{body}));}
  catch(e){setError(e.message);}finally{setPending(false);}
 }
 return <div className="auth-page"><header className="app-head"><div className="brand"><span className="logo"><Activity size={22}/></span><b dir="ltr">Scania <em>DTC</em></b></div><Language {...{lang,setLang,t}}/></header>
  <main className="auth-main"><section className="auth-hero"><span className="tile"><Truck size={27}/></span><h1>{t.homeTitle}</h1><p>{t.intro}</p></section>
  <section className="panel auth"><h2>{t[register?'registerTitle':'authTitle']}</h2>{register&&<p>{t.trial}</p>}
  <form onSubmit={submit}><label>{t.email}<input dir="ltr" type="email" name="email" autoComplete="email" maxLength="254" required/></label>
  <label>{t.password}<input dir="ltr" name="password" type="password" autoComplete={register?'new-password':'current-password'} minLength="10" maxLength="72" required/></label>
  {error&&<p role="alert" className="notice error">{t[error]??t.network}</p>}
  <button type="submit" className="button primary" disabled={pending}>{t[pending?'loading':register?'register':'login']}</button></form>
  <button className="button secondary" onClick={()=>{setRegister(!register);setError('');}} disabled={pending}>{t[register?'login':'register']}</button></section></main>
 </div>;
}
function FaultCard({item,t,lang,system,saved,open}) {
 const Arrow=lang==='fa'?ArrowLeft:ArrowRight;
 return <button className="panel fault" onClick={open}><span className="fault-body"><span className="code" dir="ltr">{system} {item.code}</span><span className="fault-title" dir="auto">{title(item,lang)}</span></span>
 <span className="fault-action">{saved&&<Bookmark size={16} fill="currentColor" aria-label={t.saved}/>}<Arrow size={19}/></span></button>;
}
function Details({fault,t,lang,setLang,system,saved,note,onClose,onBookmark,onNote,onCopy}) {
 const [draft,setDraft]=useState(note),[savedNote,setSavedNote]=useState(false);
 const dialog=useRef(null);
 useEffect(()=>{dialog.current.showModal();},[]);
 return <dialog ref={dialog} onClose={onClose}><header><span className="code" dir="ltr">{system} {fault.code}</span><button className="icon-btn" aria-label={t.close} onClick={()=>dialog.current.close()}><X size={22}/></button></header>
 <h2>{t.details}</h2><Language {...{lang,setLang,t}}/><p className="technical" dir="auto">{fault.text[lang]??fault.text.ru}</p>
 <div className="action-row"><button className="button secondary compact" onClick={onBookmark}><Bookmark size={16} fill={saved?'currentColor':'none'}/>{t[saved?'remove':'save']}</button>
 <button className="button secondary compact" onClick={onCopy}>{t.noteCopy}</button><a className="button secondary compact" href={fault.url} target="_blank" rel="noreferrer">{t.source}<ArrowUpRight size={16}/></a></div>
 <form onSubmit={e=>{e.preventDefault();onNote(draft);setSavedNote(true);}}><label>{t.notes}<textarea value={draft} onChange={e=>{setDraft(e.target.value);setSavedNote(false);}} maxLength={3000} rows={3}/></label>
 <button className="button primary compact">{savedNote?<><Check size={16}/>{t.noteSaved}</>:t.save}</button></form></dialog>;
}
function Assistant({t,lang,catalog,model,canDownload,onDownload,card,find}){
 const [question,setQuestion]=useState(''),[results,setResults]=useState(null),[busy,setBusy]=useState(false),[failed,setFailed]=useState(false);
 const worker=useRef(null),nextID=useRef(0);
 useEffect(()=>{
  if(!model)return;
  const instance=new Worker(new URL('./assistant.worker.js',import.meta.url),{type:'module'});
  worker.current=instance;
  instance.postMessage({type:'setup',faults:catalog.data.faults,categories:catalog.data.categories,language:lang,model});
  instance.onmessage=({data})=>{
   if(data.id!==undefined&&data.id!==nextID.current)return;
   setFailed(!!data.error);setResults(data.results??null);setBusy(false);
  };
  instance.onerror=()=>{setFailed(true);setBusy(false);};
  setBusy(false);setResults(null);setFailed(false);
  return ()=>{instance.terminate();worker.current=null;};
 },[catalog,lang,model]);
 return <><section className="panel welcome"><span className="tile"><Activity size={24}/></span><h1>{t.assistant}</h1><p>{model?t.assistantIntro:t.modelHelp}</p>
  {model?<form onSubmit={e=>{e.preventDefault();if(!worker.current)return;setBusy(true);setFailed(false);worker.current.postMessage({type:'rank',id:++nextID.current,query:question});}}>
   <textarea aria-label={t.symptom} value={question} onChange={e=>setQuestion(e.target.value)} placeholder={t.symptom} rows={3} maxLength={350} required/>
   <button className="button primary" disabled={busy||!question.trim()}><Search size={19}/>{t[busy?'pending':'analyze']}</button></form>:
   <button className="button primary" onClick={onDownload} disabled={!canDownload}><ArrowDownToLine size={19}/>{t.modelDownload}</button>}
  </section>
  {failed&&<p role="alert" className="notice error">{t.format}</p>}
  {results&&<section><h2 className="subhead">{t.suggest}</h2>{results.length?<div className="cards">{results.flatMap(entry=>{const fault=find(entry.id);return fault?[card(fault)]:[];})}</div>:<p className="notice">{t.noSuggestion}</p>}</section>}
 </>;
}

createRoot(document.getElementById('root')).render(<App/>);
