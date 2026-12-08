import { Armchair, BookOpen, CalendarDays, ChevronDown, Clock3, ConciergeBell, ScanLine, UsersRound, Utensils } from 'lucide-react';
import { addDays, ADVANCE_DAYS, formatDate, localNow, TIMES, serviceSlotValid } from '../../shared/service-time.mjs';
import { maxParty, seatById, tableNumber } from '../../shared/room.mjs';
import { Chair } from './UI';
import type { Mode, Slot, Visit } from '../types';
type Props={tableside:boolean;mode:Mode;setMode:(m:Mode)=>void;slot:Slot;setSlot:(s:Slot)=>void;party:number;setParty:(n:number)=>void;group:string[];busy:boolean;onAction:()=>void;onRecover:()=>void;onChange:()=>void;visit:Visit|null;onCard:()=>void};
export function Desk({tableside,mode,setMode,slot,setSlot,party,setParty,group,busy,onAction,onRecover,onChange,visit,onCard}:Props) {
  const today=localNow().date;
  const hasSeat=group.length>0;
  function changeDate(value:string) {
    if(!value || value<today || value>addDays(today,ADVANCE_DAYS))return;
    const valid=TIMES.filter(t=>serviceSlotValid(value,t));
    if(!valid.length){setSlot({date:addDays(value,1),time:TIMES[0]});return;}
    setSlot({date:value,time:valid.includes(slot.time)?slot.time:valid[0]});
  }
  return <section className="desk" aria-label="Visit options" id="desk"><div className="desk-inner">
    <div className="desk-top"><div className="desk-title"><span className="desk-mark"><ConciergeBell size={25} strokeWidth={1.25}/></span><h2>{visit?'Your table':'Your visit'}</h2></div>
      {tableside && <div className="mode-switch" aria-label="Visit type"><button className={mode==='reserve'?'active':''} aria-pressed={mode==='reserve'} onClick={()=>setMode('reserve')}><CalendarDays size={15}/>Reserve a table</button><button className={mode==='order'?'active':''} aria-pressed={mode==='order'} onClick={()=>setMode('order')}><Utensils size={15}/>Order at the table</button></div>}
    </div>
    {visit ? <div className="visit-bar"><div><span className="field-label">Your sitting</span><strong>Table {tableNumber(visit.table)} · {formatDate(visit.date,true)} · {visit.time}</strong></div><button className="quiet-button" onClick={onCard}>Visit details</button>{tableside && <button className="primary" onClick={onAction}><BookOpen size={17}/>Open the menu</button>}</div> : <>
      <div className="desk-form">
        <label className="control field-date"><CalendarDays size={21}/><span className="field-text"><span className="field-label">Visit date</span><span className="field-value">{formatDate(slot.date)}</span></span><ChevronDown size={14} className="chev"/><input type="date" aria-label="Visit date" min={today} max={addDays(today,ADVANCE_DAYS)} value={slot.date} onClick={e=>{try{e.currentTarget.showPicker();}catch{}}} onChange={e=>changeDate(e.target.value)}/></label>
        <label className="control"><Clock3 size={21}/><span className="field-text"><span className="field-label">Arrival time</span><span className="field-value">{slot.time}</span></span><ChevronDown size={14} className="chev"/><select aria-label="Arrival time" value={slot.time} onChange={e=>setSlot({...slot,time:e.target.value})}>{TIMES.filter(t=>serviceSlotValid(slot.date,t)).map(t=><option key={t}>{t}</option>)}</select></label>
        <label className="control"><UsersRound size={21}/><span className="field-text"><span className="field-label">Party size</span><span className="field-value">{party} {party===1?'guest':'guests'}</span></span><ChevronDown size={14} className="chev"/><select aria-label="Party size" value={party} onChange={e=>setParty(Number(e.target.value))}>{Array.from({length:maxParty},(_,i)=><option key={i} value={i+1}>{i+1} {i?'guests':'guest'}</option>)}</select></label>
        <button className="primary desk-action" onClick={onAction} disabled={busy}>{mode==='order' && hasSeat?<BookOpen size={17}/>:<Chair size={18}/>} {hasSeat?(mode==='reserve'?'Reserve these seats':'Open the menu'):'Choose seats'}</button>
      </div>
      {hasSeat && <div className="desk-note"><span>Table {tableNumber(seatById(group[0])?.tableId)} · {group.length===1?'Seat':'Seats'} {group.map(s=>seatById(s)?.number).join(', ')}</span><button className="inline-link" onClick={onChange}>Change seats</button></div>}
      {mode==='order' && <div className="desk-note"><button className="inline-link" onClick={onRecover}>Use an existing reservation</button></div>}
    </>}
  </div></section>;
}
