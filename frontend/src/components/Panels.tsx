import { useEffect, useState, type FormEvent } from 'react';
import { BookOpen, CalendarDays, Check, CheckCheck, ClipboardCopy, Clock3, Coffee, ConciergeBell, Minus, Plus, ReceiptText, Search, ShoppingBag, Sparkle, UsersRound, Utensils, X } from 'lucide-react';
import { tables,seats,seatById,seatBlocks,tableNumber } from '../../shared/room.mjs';
import { dishes,categories,money } from '../../shared/catalog.mjs';
import { formatDate,minutes,clock,SITTING_MINUTES } from '../../shared/service-time.mjs';
import { dining,errorMessage,savedVisits } from '../api';
import { asset } from '../runtime';
import { Chair,StatusDot } from './UI';
import type { Availability,Cart,EmailStatus,Mode,Slot,Visit } from '../types';
function seatNames(group: string[]) {return group.map(id=>seatById(id)?.number).join(', ');}
function Summary({slot,group}:{slot:Slot;group:string[]}) {
  return <div className="place-summary"><div><CalendarDays size={16}/>{formatDate(slot.date,true)} · {slot.time}–{clock(minutes(slot.time)+SITTING_MINUTES)}</div><div><Chair size={17}/>Table {tableNumber(seatById(group[0])?.tableId)} · {group.length===1?'Seat':'Seats'} {seatNames(group)}</div></div>;
}
export function SeatGuide({status,party,slot,pick,group,waiting,mode,recover}:{status:Availability;party:number;slot:Slot;pick:(id:string)=>void;group:string[];waiting:boolean;mode:Mode;recover:()=>void}) {
  return <><p className="panel-intro">{formatDate(slot.date)} · {slot.time} · {party} {party===1?'guest':'guests'}</p>
    <p className="hint">{party>1?'Choose a chair with room for your party. Adjacent seats at its table will be selected together.':'Choose an available chair to see the room from its table.'}</p>
    {waiting && <p role="status">Checking chairs…</p>}
    <div className="table-list">{tables.map(table=>{
      const row=seats.filter(s=>s.tableId===table.id);
      const fits=row.some(s=>seatBlocks(s.id,party,status).length>0);
      return <section className="table-entry" key={table.id}><div className="table-line"><div><div className="smallcaps">Table {tableNumber(table.id)}</div><h3>{table.name}</h3></div><span className="capacity"><UsersRound size={14}/>{row.length}</span></div>
        <div className="seat-row">{row.map(s=>{const state=status[s.id] || 'checking';const usable=seatBlocks(s.id,party,status).length>0;
          return <button className={'seat-token ' + state + (group.includes(s.id)?' selected':'')} key={s.id} disabled={!usable} onClick={()=>pick(s.id)} aria-label={'Table '+tableNumber(table.id)+', seat '+s.number+', '+state+(usable?'':', unavailable for this party')} title={state==='available'&&!usable?'No adjacent group of this size':state}><Chair size={16}/> {String(s.number).padStart(2,'0')}</button>;})}</div>
          {!fits&&!waiting && <small>{row.length<party?'This table seats '+row.length+'.':'No adjacent group available for this sitting.'}</small>}
      </section>;
    })}</div>{mode==='order' && <button className="text-button" onClick={recover}><Search size={16}/>Use an existing reservation</button>}</>;
}
export function GuestForm({slot,group,confirmationEmail,onSubmit,busy}:{
  slot:Slot;group:string[];confirmationEmail:boolean;onSubmit:(n:string,e:string)=>void;busy:boolean
}) {
  const submit=(e:FormEvent<HTMLFormElement>)=>{e.preventDefault();const d=new FormData(e.currentTarget);onSubmit(String(d.get('name')).trim(),String(d.get('email')).trim());};
  return <><Summary slot={slot} group={group}/><form className="details-form" onSubmit={submit}><label>Full name<input name="name" autoComplete="name" required minLength={2} maxLength={80} placeholder="First and last name"/></label><label>Email address<input name="email" type="email" autoComplete="email" required maxLength={200} placeholder="guest@example.com"/></label><p className="hint">{confirmationEmail ? 'Your reservation details will be sent to this email address.' : 'Your reservation code appears after booking.'}</p><button className="primary full" disabled={busy}><CalendarDays size={17}/>{busy?'Reserving…':'Confirm reservation'}</button></form></>;
}
function Stepper({value,update,label}:{value:number;update:(v:number)=>void;label:string}) {
  return value ? <div className="stepper"><button aria-label={'Remove one '+label} onClick={()=>update(value-1)}><Minus size={14}/></button><span aria-live="polite">{value}</span><button aria-label={'Add one '+label} disabled={value>=12} onClick={()=>update(value+1)}><Plus size={14}/></button></div>:<button className="add-button" aria-label={'Add '+label} onClick={()=>update(1)}><Plus size={14}/>Add</button>;
}
export function MenuBook({cart,update,category,setCategory,canOrder,choose,review}:{cart:Cart;update:(id:string,n:number)=>void;category:string;setCategory:(s:string)=>void;canOrder:boolean;choose?:()=>void;review:()=>void}) {
  const count=Object.values(cart).reduce((a,b)=>a+b,0);
  const total=dishes.reduce((a,d)=>a+(cart[d.id]||0)*d.price,0);
  return <><div className="menu-chapters" aria-label="Menu categories">{categories.map(c=><button key={c} className={category===c?'selected':''} aria-pressed={category===c} onClick={()=>setCategory(c)}>{c}</button>)}</div>
    <div className="menu-page" key={category}><div className="chapter-heading"><span/><h3>{category}</h3><span/></div>
    {dishes.filter(d=>d.category===category).map(d=><article className="dish" key={d.id}>
      <div className="dish-head"><h4>{d.name}</h4><span>{money(d.price)}</span></div><p>{d.description}</p>
      {canOrder&&<Stepper value={cart[d.id]||0} update={n=>update(d.id,n)} label={d.name}/>}</article>)}</div>
    <div className="panel-actions">
      {canOrder && <button className="primary full" disabled={!count} onClick={review}>
        <ShoppingBag size={17}/>{count ? 'Review order · '+count+' · '+money(total) : 'Add a dish to your order'}
      </button>}
      {!canOrder && choose && <button className="primary full" onClick={choose}><Chair/>Choose a seat to order</button>}
      {!canOrder && !choose && <p className="hint">Orders are available during your sitting.</p>}
    </div></>;
}
export function CartReview({cart,update,notes,setNotes,group,slot,back,submit,busy,canOrder}:{cart:Cart;update:(id:string,n:number)=>void;notes:string;setNotes:(s:string)=>void;group:string[];slot:Slot;back:()=>void;submit:()=>void;busy:boolean;canOrder:boolean}) {
  const chosen=dishes.filter(d=>cart[d.id]>0);
  return <><Summary slot={slot} group={group}/><div className="cart-lines">{chosen.map(d=><div className="cart-line" key={d.id}><div><h3>{d.name}</h3><span>{money(d.price)} each</span><Stepper label={d.name} value={cart[d.id]} update={n=>update(d.id,n)}/></div><strong>{money(d.price*cart[d.id])}</strong></div>)}</div>
    {!chosen.length&&<p className="panel-intro">Your order is empty.</p>}<button className="text-button" onClick={back}><BookOpen size={16}/>Back to the menu</button>
    <label className="notes-label">Special instructions <span>(optional)</span><textarea maxLength={400} rows={3} value={notes} onChange={e=>setNotes(e.target.value)} placeholder="Any requests for the kitchen?"/></label>
    <div className="total-line"><span>Total</span><strong>{money(chosen.reduce((s,d)=>s+d.price*cart[d.id],0))}</strong></div>
    {!canOrder && <p className="hint">Orders are available during your sitting.</p>}
    <button className="primary full" onClick={submit} disabled={busy || !chosen.length || !canOrder}>
      <Utensils size={16}/>{busy ? 'Sending…' : 'Confirm demo order'}
    </button></>;
}
const emailMessage: Record<EmailStatus, string> = {
  accepted: 'A confirmation email was sent.',
  disabled: 'Show this reference when you arrive.',
  sending: 'Sending your confirmation email…',
  unavailable: 'Email confirmation is unavailable. Keep this reference for your visit.',
};

export function VisitCard({visit,menu,trackError}:{visit:Visit;menu?:()=>void;trackError:string}) {
  const [copied,setCopied]=useState(false), [copyError,setCopyError]=useState(false);
  useEffect(()=>{setCopied(false);setCopyError(false);},[visit.code]);
  async function copy() {try{await navigator.clipboard.writeText(visit.code);setCopied(true);}catch{setCopyError(true);}}
  return <><div className="reservation-card"><div className="card-crest"><i/><div className="card-emblem"><img src={asset('/goldener_hirsch_emblem.png')} alt="Goldener Hirsch emblem"/></div><i/></div>
    <div className="smallcaps">Goldener Hirsch</div><div className="card-subtitle">Fine Dining · Deutsche Küche</div>
    <h3>{visit.kind==='reservation'?'Reservation card':'Table card'}</h3><p className="guest-name">{visit.name}</p>
    <div className="ticket-details"><span>Visit date<strong>{formatDate(visit.date)}</strong></span><span>Arrival<strong>{visit.time}–{visit.until}</strong></span><span>Table {tableNumber(visit.table)}<strong>{visit.party===1?'Seat':'Seats'} {seatNames(visit.seats)}</strong></span><span>Party size<strong>{visit.party} {visit.party===1?'guest':'guests'}</strong></span></div>
    <div className="reference"><div className="smallcaps">Visit reference</div><code>{visit.code}</code><button className="text-button" onClick={copy}>{copied?<Check size={14}/>:<ClipboardCopy size={14}/>} {copied?'Copied':'Copy reference'}</button>{copyError&&<small>Select and copy the reference above.</small>}</div>
    {visit.emailStatus && <p className="hint" role="status">{emailMessage[visit.emailStatus]}</p>}
    <span className="ticket-demo">{visit.expired ? 'Sitting ended' : visit.kind === 'reservation' ? 'Reservation confirmed' : 'Table service'}</span>
    </div>
    {visit.orders.length>0&&<div className="order-statuses"><h3>Your orders</h3>{visit.orders.map((o,i)=><article key={o.code}><div className="order-status-line"><strong>{visit.orders.length===1?'Table order':'Order '+(visit.orders.length-i)}</strong><span className="order-state"><StatusDot state="available"/>{o.status}</span></div><p>{o.status==='Scheduled'?'Scheduled for '+formatDate(visit.date,true)+' at '+visit.time+'.':o.status==='Received'?'The demo kitchen has received your order.':o.status==='Preparing'?'The demo kitchen is preparing your dishes.':'Your demo order is ready to serve.'}</p>{o.items.map(line=><div className="receipt-line" key={line.id}><span>{line.quantity} × {line.name}</span><span>{money(line.quantity*line.price)}</span></div>)}{o.instructions&&<p>Kitchen note · {o.instructions}</p>}<div className="receipt-line receipt-total"><b>Total</b><b>{money(o.total)}</b></div></article>)}{trackError&&<p className="hint">{trackError}</p>}</div>}
    {menu && !visit.expired && <button className="primary full" onClick={menu}><BookOpen size={17}/>Open the menu</button>}</>;
}
export function VisitLookup({open}:{open:(v:Visit)=>void}) {
  const [code,setCode]=useState(''),[visits,setVisits]=useState<Visit[]>([]),[busy,setBusy]=useState(false),[load,setLoad]=useState(true),[error,setError]=useState('');
  useEffect(()=>{const ctl=new AbortController();const keys=savedVisits();Promise.allSettled(keys.map(c=>dining.visit(c,ctl.signal))).then(results=>{if(!ctl.signal.aborted){setVisits(results.flatMap(r=>r.status==='fulfilled'?[r.value]:[]));if(results.some(r=>r.status==='rejected'&&r.reason?.status!==404)) setError('Some saved visits could not be loaded. You can retry with a visit reference.');setLoad(false);}});return()=>ctl.abort();},[]);
  async function retrieve(e:FormEvent) {e.preventDefault();setBusy(true);setError('');try{const v=await dining.visit(code.trim().toUpperCase());open(v);}catch(e){setError(errorMessage(e));}finally{setBusy(false);}}
  return <><p className="panel-intro">Enter your reference to see your visit details.</p>
    {load&&<p role="status" className="hint">Finding saved visits…</p>}
    {visits.length>0&&<div className="saved-visits">{visits.map(v=><button key={v.code} onClick={()=>open(v)}><CalendarDays size={21}/><span><strong>Table {tableNumber(v.table)} · {v.name}</strong><small>{formatDate(v.date,true)} · {v.time} · {v.party} {v.party===1?'guest':'guests'}{v.expired?' · Ended':''}</small></span><BookOpen size={16}/></button>)}</div>}
    <form className="details-form" onSubmit={retrieve}><label>Visit reference<input value={code} onChange={e=>setCode(e.target.value)} required maxLength={28} placeholder="GH-XXXX-XXXX-XXXX-XXXX" autoCapitalize="characters" spellCheck={false}/></label><button className="primary full" disabled={busy}><Search size={16}/>{busy?'Finding visit…':'Find my visit'}</button></form>
    {error&&<p className="form-error" role="alert">{error}</p>}</>;
}
