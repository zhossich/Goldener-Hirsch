import React, { useCallback, useEffect, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { Clock3, Menu as MenuIcon, RefreshCw, X } from 'lucide-react';
import { dining, DiningServiceError, errorMessage, remember } from './api';
import { asset } from './runtime';
import { seatBlocks } from '../shared/room.mjs';
import { defaultSlot, localNow, minutes, serviceSlotValid } from '../shared/service-time.mjs';
import { Scene } from './components/Scene';
import { Desk } from './components/Desk';
import { Dialog } from './components/UI';
import { Sound } from './components/Sound';
import { SeatGuide,GuestForm,MenuBook,CartReview,VisitCard,VisitLookup } from './components/Panels';
import type { Availability,Cart,Mode,Panel,Settings,Slot,Visit } from './types';
function App() {
  const [settings,setSettings] = useState<Settings>({ tableside: false, confirmationEmail: false });
  const [mode,setMode]=useState<Mode>('reserve'),[slot,setSlot]=useState<Slot>(()=>defaultSlot()),[party,setParty]=useState(2);
  const [availability,setAvailability]=useState<{key:string;values:Availability}>({key:'',values:{}});
  const [networkError,setNetworkError]=useState(''),[reload,setReload]=useState(0);
  const [anchor,setAnchor]=useState<string|null>(null),[group,setGroup]=useState<string[]>([]),[visit,setVisit]=useState<Visit|null>(null);
  const [panel,setPanel]=useState<Panel>(null),[message,setMessage]=useState(''),[busy,setBusy]=useState(false),[trackerError,setTrackerError]=useState('');
  const [cart,setCart]=useState<Cart>({}),[notes,setNotes]=useState(''),[category,setCategory]=useState('Vorspeisen');
  const [expanded,setExpanded]=useState(false),[dim,setDim]=useState(false),[mobileNav,setMobileNav]=useState(false);
  const attempt=useRef<{fingerprint:string;id:string}|null>(null), writing=useRef(false);
  const slotKey=slot.date+' '+slot.time, status=availability.key===slotKey?availability.values:{};
  const local = localNow();
  const walkInSlot = slot.date === local.date && minutes(slot.time) <= local.minute
    && serviceSlotValid(slot.date, slot.time);
  const canOrder = settings.tableside && (visit ? visit.canOrder : Boolean(anchor && mode === 'order' && walkInSlot));

  useEffect(() => {
    const controller = new AbortController();
    dining.settings(controller.signal).then(setSettings).catch(() => {
      // Keep the booking page available when restaurant settings are unavailable.
    });
    return () => controller.abort();
  }, []);

  function open(p:Panel) {
    setMobileNav(false); setMessage(''); setPanel(p);
    const scene=document.getElementById('room');
    if(p==='menu'&&scene&&scene.getBoundingClientRect().bottom<window.innerHeight*.4)
      scene.scrollIntoView({block:'start',behavior:'auto'});
  }
  const close=useCallback(()=>{if(!writing.current){setPanel(null);setMessage('');}},[]);
  function clearSeat(){setAnchor(null);setGroup([]);setVisit(null);setDim(false);}
  function changeSlot(next:Slot){clearSeat();setMessage('');setSlot(next);}
  function changeParty(n:number){clearSeat();setMessage('');setParty(n);}
  function changeMode(m:Mode) {
    setMobileNav(false);setMessage('');setExpanded(false);
    if (m === 'order' && !settings.tableside) return;
    if (m !== mode || (visit && m === 'reserve')) {
      clearSeat();
      setCart({});
      setNotes('');
      setSlot(defaultSlot(m === 'order'));
      setParty(m === 'order' ? 1 : 2);
    }
    setMode(m);
  }
  useEffect(()=>{
    const ctl=new AbortController();let running=false;
    async function refresh(){
      if(running) return;running=true;
      try{const v=await dining.availability(slot,ctl.signal);if(!ctl.signal.aborted){setAvailability({key:slotKey,values:v.seats});setNetworkError('');}}
      catch(e){if(!ctl.signal.aborted){setAvailability({key:'',values:{}});setNetworkError(errorMessage(e));}}
      finally{running=false;}
    }
    refresh();const interval=setInterval(refresh,25000);
    return()=>{ctl.abort();clearInterval(interval);};
  },[slot.date,slot.time,reload]);
  useEffect(()=>{
    if(!expanded)return;
    const fn=(e:KeyboardEvent)=>{if(e.key==='Escape'&&!panel)setExpanded(false);};
    document.addEventListener('keydown',fn);return()=>document.removeEventListener('keydown',fn);
  },[expanded,panel]);
  useEffect(()=>{
    if (!visit?.code) return;
    const id=visit.code,ctl=new AbortController();let running=false;setTrackerError('');
    const refresh=async()=>{if(running)return;running=true;try{const v=await dining.visit(id,ctl.signal);if(!ctl.signal.aborted){setVisit(v);setTrackerError('');}}catch{if(!ctl.signal.aborted)setTrackerError('Visit updates are temporarily unavailable. Retrying…');}finally{running=false;}};
    refresh();const timer=setInterval(refresh,10000);return()=>{ctl.abort();clearInterval(timer);};
  },[visit?.code]);
  function choose(id:string) {
    if(writing.current)return;
    const blocks=seatBlocks(id,party,status);
    if(!blocks.length){open('seats');setMessage('This chair has too few adjacent seats for your party. Choose another group below.');return;}
    const selectedBlock:string[] = blocks[0];
    setVisit(null);setGroup([id,...selectedBlock.filter(seat=>seat!==id)]);setAnchor(id);setDim(false);open(null);
    if(document.getElementById('room')!.getBoundingClientRect().bottom<200)document.getElementById('room')?.scrollIntoView({block:'start',behavior:'auto'});
  }
  function returnToEntrance(){clearSeat();open(null);}
  function beginOrder(){
    if (!settings.tableside) return;
    changeMode('order');
    open('seats');
  }
  function action(){
    if (visit) { open(settings.tableside ? 'menu' : 'card'); return; }
    if(!group.length){open('seats');return;}
    if(!group.every(s=>status[s]==='available')){clearSeat();open('seats');setMessage('Your selected chairs are unavailable. Please choose a new group.');return;}
    open(mode==='reserve'?'guest':'menu');
  }
  function enterVisit(v:Visit,resetCart=true) {
    remember(v.code);setVisit(v);setSlot({date:v.date,time:v.time});setParty(v.party);setGroup(v.seats);
    setAnchor(v.seats[0]);setDim(false);if(resetCart){setCart({});setNotes('');}setMode(settings.tableside ? 'order' : 'reserve');setExpanded(false);open('card');
  }
  function update(id:string,n:number){setCart(prev=>{const next={...prev};if(!n)delete next[id];else next[id]=Math.min(12,n);return next;});}
  async function submit(kind:'reservation'|'order',name='',email='') {
    if (writing.current || (!group.length && !visit)) return;
    if (kind === 'order' && !canOrder) {
      setMessage('Orders are available during your sitting.');
      return;
    }
    const place={...slot,seats:group,party},items=Object.entries(cart).map(([id,quantity])=>({id,quantity}));
    const orderPlace=visit?{visitCode:visit.code}:place;
    const fingerprint=JSON.stringify(kind==='reservation'?[kind,place,name,email]:[kind,orderPlace,items,notes]);
    if(attempt.current?.fingerprint!==fingerprint)attempt.current={fingerprint,id:Array.from(crypto.getRandomValues(new Uint8Array(16)),b=>b.toString(16).padStart(2,'0')).join('')};
    const requestId=attempt.current.id;
    writing.current=true;setBusy(true);setMessage('');
    try{
      const v=kind==='reservation'?await dining.reserve({...place,name,email,requestId}):await dining.order({...orderPlace,items,instructions:notes,requestId});
      attempt.current=null;enterVisit(v,kind==='order');setReload(r=>r+1);
    }catch(e){
      if(e instanceof DiningServiceError&&e.status===409&&!visit){clearSeat();setPanel('seats');setReload(r=>r+1);}
      setMessage(errorMessage(e));
    }finally{writing.current=false;setBusy(false);}
  }
  const labels:Record<Exclude<Panel,null>,[string,string]>={seats:['Choose your seats','Goldener Hirsch'],guest:['Guest details','Reservation'],menu:['The menu',anchor?'Tableside dining':'Goldener Hirsch'],cart:['Review your order','Tableside dining'],card:[visit?.orders.length?'Your visit':'Your reservation','Goldener Hirsch'],visits:['My visit','The host’s desk']};
  return <><div aria-hidden={panel?true:undefined} inert={panel?true:undefined}>
    <header className="topbar"><div className="mast"><button className="brand" onClick={()=>{returnToEntrance();setExpanded(false);setMobileNav(false);window.scrollTo({top:0});}} aria-label="Goldener Hirsch, return to entrance"><span className="brand-mark" aria-hidden="true"><img className="brand-stag" src={asset('/goldener_hirsch_logo.png')} alt=""/></span><span><b>Goldener Hirsch</b><small>FINE DINING · DEUTSCHE KÜCHE</small></span></button>
      <nav className={'main-nav '+(mobileNav?'nav-open':'')} aria-label="Main navigation"><button className="nav-room active" onClick={()=>{setMobileNav(false);document.getElementById('room')?.scrollIntoView({block:'nearest'});}}>Dining room</button>{settings.tableside && <button onClick={()=>open('menu')}>The menu</button>}<button onClick={()=>open('visits')}>My visit</button></nav>
      <div className="header-tools"><Sound/><button className="mobile-toggle" aria-label={mobileNav?'Close navigation':'Open navigation'} aria-expanded={mobileNav} onClick={()=>setMobileNav(!mobileNav)}>{mobileNav?<X size={21}/>:<MenuIcon size={21}/>}</button></div></div></header>
    <main><Scene anchor={anchor} party={party} status={status} onSeat={choose} onGuide={()=>open('seats')} onMenu={settings.tableside ? () => open('menu') : undefined} onReturn={returnToEntrance} expanded={expanded} onExpand={()=>setExpanded(!expanded)} dim={dim} onDim={()=>setDim(!dim)} reserveAction={anchor&&!visit&&mode==='reserve'?action:undefined}/>
      {!expanded&&<Desk tableside={settings.tableside} mode={mode} setMode={changeMode} slot={slot} setSlot={changeSlot} party={party} setParty={changeParty} group={group} busy={busy || !Object.keys(status).length&&!visit} onAction={action} onRecover={()=>open('visits')} onChange={()=>open('seats')} visit={visit} onCard={()=>open('card')}/>}
      {networkError&&!visit&&<div className="network-alert" role="alert">{networkError}<button className="inline-link" onClick={()=>setReload(r=>r+1)}><RefreshCw size={14}/>Retry</button></div>}
    </main>
    {!expanded&&<footer className="site-foot"><span><i className="demo-diamond"/>Goldener Hirsch · Fine Dining · Deutsche Küche</span><span><Clock3 size={14}/> Daily 12:00–22:30 <i className="foot-divider"/> UTC+5</span></footer>}
  </div>
  {panel&&<Dialog key={panel} title={labels[panel][0]} caption={labels[panel][1]} onClose={close} kind={panel==='menu'?'book-drawer':panel==='card'?'card-drawer':''}>
    <div className="drawer-content" aria-busy={busy}>{message&&<p className="form-error" role="alert">{message}</p>}
    {panel==='seats'&&<>{networkError&&<p className="form-error">{networkError} <button onClick={()=>setReload(r=>r+1)} className="inline-link">Retry</button></p>}<SeatGuide slot={slot} status={status} party={party} pick={choose} group={group} waiting={!Object.keys(status).length&&!networkError} mode={mode} recover={()=>open('visits')}/></>}
    {panel==='guest'&&<GuestForm slot={slot} group={group} confirmationEmail={settings.confirmationEmail} onSubmit={(n,e)=>submit('reservation',n,e)} busy={busy}/>}
    {panel === 'menu' && settings.tableside && <MenuBook
      cart={cart} update={update} category={category} setCategory={setCategory} canOrder={canOrder}
      choose={!visit && !anchor ? beginOrder : undefined} review={() => open('cart')}
    />}
    {panel === 'cart' && settings.tableside && <CartReview
      cart={cart} update={update} notes={notes} setNotes={setNotes} group={group} slot={slot}
      back={() => open('menu')} submit={() => submit('order')} busy={busy} canOrder={canOrder}
    />}
    {panel==='card'&&visit&&<VisitCard visit={visit} menu={settings.tableside ? () => open('menu') : undefined} trackError={trackerError}/>}
    {panel==='visits'&&<VisitLookup open={v=>enterVisit(v)}/>}
    </div></Dialog>}</>;
}
createRoot(document.getElementById('root')!).render(<App/>);
