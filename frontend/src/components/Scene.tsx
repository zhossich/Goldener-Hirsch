import { useEffect, useLayoutEffect, useRef, useState, type CSSProperties } from 'react';
import { BookOpen, CalendarDays, ChevronLeft, ChevronRight, Eye, Flame, List, RotateCcw, Scan, X } from 'lucide-react';
import { seats, tables, seatBlocks, seatById, tableNumber } from '../../shared/room.mjs';
import { chairOutlines, lowerCushions, seatCameras, viewpoints } from '../scene-art';
import { asset } from '../runtime';
import { Chair, StatusDot } from './UI';
import type { Availability } from '../types';
type Props = {
  anchor:string|null; party:number; status:Availability; onSeat:(id:string)=>void;
  onGuide:()=>void; onMenu?:()=>void; onReturn:()=>void;
  expanded:boolean; onExpand:()=>void; dim:boolean; onDim:()=>void;
  reserveAction?:()=>void;
};
type Size = { w:number; h:number };
function cover(size:Size, ratio:number, x:number, y:number) {
  const width = Math.max(size.w, size.h * ratio);
  const height = width / ratio;
  return { width, height, left:(size.w-width)*x, top:(size.h-height)*y };
}
const zones = [
  {label:'Staircase',x:0}, {label:'Centre',x:.50}, {label:'Windows',x:1}
];
const clamp = (value:number) => Math.max(-1,Math.min(1,value));
const warmed = new Set<string>();
function warmView(id:string) {
  const view = viewpoints[seatCameras[id].view].file;
  if (warmed.has(view)) return;
  warmed.add(view);
  const image = new Image();
  image.src = asset('/art/'+view+'.webp');
}
export function Scene({anchor,party,status,onSeat,onGuide,onMenu,onReturn,expanded,onExpand,dim,onDim,reserveAction}:Props) {
  const room = useRef<HTMLElement>(null);
  const lookPlane = useRef<HTMLDivElement>(null);
  const orientation = useRef({x:0,y:0});
  const touch = useRef<{x:number;y:number}|null>(null);
  const reduced = useRef(false);
  const [size,setSize] = useState<Size>({w:0,h:0});
  const [hover,setHover] = useState<string|null>(null);
  const [previousSeat,setPreviousSeat] = useState<string|null>(null);
  const [loadedView,setLoadedView] = useState('');
  const [artRatio,setArtRatio] = useState<Record<string,number>>({});
  const [zone,setZone] = useState(1);
  useLayoutEffect(() => {
    const element = room.current!;
    const resize = () => setSize({w:element.clientWidth,h:element.clientHeight});
    resize();
    const observer = new ResizeObserver(resize);
    observer.observe(element);
    return () => observer.disconnect();
  },[]);
  function look(x:number,y:number) {
    orientation.current = {x:clamp(x),y:clamp(y)};
    lookPlane.current?.style.setProperty('--look-x',(-orientation.current.x*2.15)+'%');
    lookPlane.current?.style.setProperty('--look-y',(-orientation.current.y*1.15)+'%');
    lookPlane.current?.style.setProperty('--yaw',(orientation.current.x*.6)+'deg');
    lookPlane.current?.style.setProperty('--pitch',(-orientation.current.y*.35)+'deg');
  }
  useEffect(() => {
    const media = matchMedia('(prefers-reduced-motion: reduce)');
    const change = () => { reduced.current=media.matches; if(media.matches) look(0,0); };
    change(); media.addEventListener('change',change);
    return () => media.removeEventListener('change',change);
  },[]);
  useEffect(() => {
    setHover(null); look(0,0);
    if(anchor) {
      setPreviousSeat(anchor);
      if(!room.current?.closest('[inert]')) room.current?.querySelector('h1')?.focus({preventScroll:true});
    }
  },[anchor]);
  const selected = seatById(anchor);
  const table = tables.find(t=>t.id===selected?.tableId);
  const focus = selected || seatById(previousSeat);
  const camera = seatCameras[focus?.id || '1-4'];
  const art = viewpoints[camera.view];
  const entrance = cover(size,2,zones[zone].x,size.w>3.15*size.h?.68:.53);
  const isNarrowView = size.w>0 && entrance.width>size.w*1.13;
  const seated = cover(size,artRatio[art.file]||art.ratio,size.w<650?art.menu[0]/100:camera.framing,art.vertical);
  // Keep the physical menu within reach even on short, wide displays.
  const menuY=seated.top+seated.height*art.menu[1]/100;
  if(menuY>size.h-52) seated.top=Math.max(size.h-seated.height,seated.top-(menuY-size.h+52));
  const focusX=entrance.left+entrance.width*(focus?.x??50)/100;
  const focusY=entrance.top+entrance.height*(focus?.y??65)/100;
  const flight = {transformOrigin:focusX+'px '+focusY+'px',
    '--aim-x':(size.w*.5-focusX)*.88+'px','--aim-y':(size.h*.56-focusY)*.76+'px'} as CSSProperties;
  const hint = !hover && size.w>860 && status['1-3']==='available' ? '1-3' : null;
  const proposed:string[] = hover ? seatBlocks(hover,party,status)[0] || [] : [];
  function gaze(clientX:number,clientY:number) {
    if(!anchor || reduced.current || !room.current) return;
    const r=room.current.getBoundingClientRect();
    look((clientX-r.left)/r.width*2-1,(clientY-r.top)/r.height*2-1);
  }
  function inspect(id:string) {setHover(id);if(status[id]==='available') warmView(id);}
  function choose(id:string) {if(status[id]==='available')onSeat(id);else setHover(id);}
  function pan(step:number) {setZone(value=>Math.max(0,Math.min(2,value+step)));setHover(null);}
  const sceneClass=['scene',anchor?'seated':'',anchor && loadedView===art.file?'view-ready':'',expanded?'expanded':'',dim?'lamp-dim':''].join(' ');
  return <section ref={room} id="room" aria-label={selected?'View from your chair':'Interactive dining room'} className={sceneClass}
    onPointerMove={e=>{if(e.pointerType==='mouse')gaze(e.clientX,e.clientY);}}
    onPointerLeave={()=>{setHover(null);if(!reduced.current)look(0,0);}}
    onTouchStart={e=>{touch.current={x:e.touches[0].clientX,y:e.touches[0].clientY};}}
    onTouchMove={e=>{if(anchor&&!reduced.current&&touch.current)look((touch.current.x-e.touches[0].clientX)/100,(touch.current.y-e.touches[0].clientY)/120);}}
    onKeyDown={e=>{if(anchor&&!reduced.current&&['ArrowLeft','ArrowRight','ArrowUp','ArrowDown'].includes(e.key)){
      e.preventDefault();look(orientation.current.x+(e.key==='ArrowRight'?.32:e.key==='ArrowLeft'?-.32:0),orientation.current.y+(e.key==='ArrowDown'?.28:e.key==='ArrowUp'?-.28:0));
    }}}>
    <div className="entrance-camera" style={flight}><div className="artplane panorama" style={entrance}>
      <img src={asset('/art/foyer.webp')} fetchPriority="high" alt="Velvet chairs in the Goldener Hirsch dining room, a brass-railed staircase on the left and arched windows overlooking the sunset on the right"/>
      {[[10.8,55.8],[48.3,55],[85.5,55]].map(([x,y])=><i key={x} aria-hidden="true" className="lamp-light" style={{left:x+'%',top:y+'%'}}/>)}
    </div></div>
    <div className="seated-camera" aria-hidden={!selected}>
      <div className="look-plane" ref={lookPlane} style={{'--seat-heading':(-camera.heading*1.5)+'%'} as CSSProperties}>
        {(anchor||previousSeat)&&<div className="artplane" style={seated}>
          <img key={art.file} src={asset('/art/'+art.file+'.webp')} alt="A set table, brass lamp and bound menu at seated eye level overlooking the Goldener Hirsch dining room"
            onLoad={e=>{const ratio=e.currentTarget.naturalWidth/e.currentTarget.naturalHeight;setArtRatio(prev=>({...prev,[art.file]:ratio}));setLoadedView(art.file);}}/>
          {selected && <>
            <i className="lamp-light" aria-hidden="true" style={{left:art.lamp[0]+'%',top:art.lamp[1]+'%'}}/>
            {onMenu && <>
              <button className="menu-cover-hit" tabIndex={-1} aria-hidden="true" style={{left:art.menu[0]+'%',top:art.menu[1]+'%'}} onClick={onMenu}/>
              <button className="object-pin menu-object" style={{left:art.menu[0]+'%',top:art.menu[1]+'%'}} onClick={onMenu}><BookOpen size={16}/>Open menu</button>
            </>}
            <button className="object-pin lamp-object" style={{left:art.lamp[0]+'%',top:art.lamp[1]+'%'}} onClick={onDim}
              aria-label={dim?'Brighten the table lamp':'Soften the table lamp'} aria-pressed={dim} title={dim?'Brighten the lamp':'Soften the lamp'}><Flame size={15}/></button>
          </>}
        </div>}
      </div>
    </div>
    <div className="scene-shade" aria-hidden="true"/>
    <div className="scene-title"><div className="scene-kicker"><i/>{selected?'AT YOUR TABLE':'FINE DINING · DEUTSCHE KÜCHE'}</div>
      {selected ? <h1 tabIndex={-1}>Table <em>{tableNumber(selected.tableId)}</em></h1> : <>
        <div className="scene-brand"><img src={asset('/goldener_hirsch_logo.png')} alt="Goldener Hirsch — Deutsche Küche"/></div>
        <h1 tabIndex={-1} className="sr-only">Goldener Hirsch — Fine Dining · Deutsche Küche</h1>
      </>}
      <p>{selected?'Seat '+String(selected.number).padStart(2,'0')+' · '+table?.name:'Select a glowing chair to take your seat.'}</p>
      {selected&&reserveAction&&<button className="view-chip reserve-in-scene" onClick={reserveAction}><CalendarDays size={15}/>Reserve these seats</button>}
    </div>
    {!selected && <div className="markers panorama" style={entrance}>
      <svg className="chair-targets" aria-hidden="true" viewBox="0 0 1080 540" preserveAspectRatio="none">
        {seats.map(s=><g key={s.id} className={'chair-area '+(status[s.id]||'checking')+(hover===s.id?' hovering':'')}
          onPointerEnter={()=>inspect(s.id)} onPointerLeave={()=>setHover(null)} onClick={()=>choose(s.id)}>
          <polygon points={chairOutlines[s.id]}/>
          {lowerCushions[s.id]&&<polygon points={lowerCushions[s.id]}/>}
        </g>)}
      </svg>
      {seats.map(s=>{
        const pointX=entrance.left+entrance.width*s.x/100;
        const visible=pointX>=12&&pointX<=size.w-12;
        if(!visible) return null;
        const state=status[s.id]||'checking';
        const label='Table '+tableNumber(s.tableId)+' · Seat '+String(s.number).padStart(2,'0');
        const shown=hover===s.id || hint===s.id;
        const edge=pointX<85?' tip-left':pointX>size.w-85?' tip-right':'';
        const when=state==='available'?'Available':state==='occupied'?'Occupied':state==='reserved'?'Reserved':'Checking';
        return <div key={s.id} className={'marker-wrap '+(shown?'raised':'')+edge} style={{left:s.x+'%',top:s.y+'%'}}>
          <button type="button" className={'seat-marker '+state+(s.id!==hover && proposed.includes(s.id)?' adjacent':'')} aria-disabled={state!=='available'} aria-label={label+', '+when} aria-describedby={shown?'tip-'+s.id:undefined}
            onPointerEnter={()=>inspect(s.id)} onPointerLeave={()=>setHover(null)} onFocus={()=>inspect(s.id)} onBlur={()=>setHover(null)}
            onClick={()=>choose(s.id)}><Chair size={17}/></button>
          {shown&&<span className="seat-tip" role="tooltip" id={'tip-'+s.id}><strong>{label}</strong><span><StatusDot state={state}/>{when}</span>
            {hover===s.id&&party>1&&state==='available'&&<small>{proposed.length?'Seats '+proposed.map(id=>seatById(id)?.number).join(' + '):'Too few adjacent seats'}</small>}</span>}
        </div>;
      })}
    </div>}
    {!selected && isNarrowView && <div className="pan-control" aria-label="Look across the entrance">
      <button aria-label="Look left" disabled={zone===0} onClick={()=>pan(-1)}><ChevronLeft size={16}/></button>
      <span aria-live="polite">{zones[zone].label}</span>
      <button aria-label="Look right" disabled={zone===2} onClick={()=>pan(1)}><ChevronRight size={16}/></button>
    </div>}
    <div className="scene-bottom">{selected?<button className="view-chip return" onClick={onReturn}><RotateCcw size={15}/>Return to Entrance</button>:
      <div className="legend" aria-label="Seat availability"><span><StatusDot state="available"/>Available</span><span><StatusDot state="reserved"/>Reserved</span><span><StatusDot state="occupied"/>Occupied</span></div>}
      <div className="scene-tools">{selected?<span className="look-hint"><Eye size={16}/><span>Look around</span></span>:
        <button className="view-chip" onClick={onGuide}><List size={16}/><span>Seat list</span></button>}
        <button className="view-chip square" aria-label={expanded?'Restore view':'Expand room view'} title={expanded?'Restore view':'Expand room view'} onClick={onExpand}>{expanded?<X size={17}/>:<Scan size={17}/>}</button></div>
    </div>
  </section>;
}
