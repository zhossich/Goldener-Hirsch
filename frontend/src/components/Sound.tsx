import { useEffect, useRef, useState } from 'react';
import { AudioLines, Check, Music2, Volume2, VolumeX, X } from 'lucide-react';
import { errorMessage } from '../api';
import { asset } from '../runtime';
function initialLevels(): [number,number] {
  try { const v: unknown = JSON.parse(localStorage.getItem('goldener-hirsch.levels') || 'null'); if (Array.isArray(v) && v.length === 2 && v.every(n => Number.isFinite(n) && n >= 0 && n <= 100)) return [v[0],v[1]]; } catch {}
  return [66,36];
}
export function Sound() {
  const [open,setOpen] = useState(false), [enabled,setEnabled] = useState(false), [muted,setMuted] = useState(false);
  const [levels,setLevels] = useState(initialLevels), [error,setError] = useState('');
  const [starting,setStarting] = useState(false);
  const audio = useRef<HTMLAudioElement[]>([]), root = useRef<HTMLDivElement>(null), toggle = useRef<HTMLButtonElement>(null), playId = useRef(0);
  useEffect(() => () => { playId.current++; audio.current.forEach(a => a.pause()); },[]);
  useEffect(() => {
    audio.current.forEach((a,i) => { a.volume = levels[i] / 100; a.muted = muted; });
    try { localStorage.setItem('goldener-hirsch.levels',JSON.stringify(levels)); } catch {}
  },[levels,muted]);
  useEffect(() => {
    if (!open) return;
    function outside(e: PointerEvent) { if (!root.current?.contains(e.target as Node)) setOpen(false); }
    function key(e: KeyboardEvent) { if (e.key === 'Escape') {setOpen(false); toggle.current?.focus();} }
    document.addEventListener('pointerdown',outside); document.addEventListener('keydown',key);
    return () => {document.removeEventListener('pointerdown',outside);document.removeEventListener('keydown',key);};
  },[open]);
  async function activate() {
    if(starting)return;
    setError('');
    const id = ++playId.current;
    if (enabled) { audio.current.forEach(a => a.pause()); setEnabled(false); return; }
    if (!audio.current.length) audio.current = ['room','chamber'].map((file,i) => {
      const a = new Audio(asset('/audio/' + file + '.ogg')); a.loop = true; a.preload = 'none'; a.volume = levels[i]/100; return a;
    });
    setStarting(true);
    try {
      audio.current.forEach(a => {a.muted = muted;});
      await Promise.all(audio.current.map(a => a.play()));
      if(id===playId.current)setEnabled(true);
    } catch(e) {
      audio.current.forEach(a=>a.pause());
      if(id===playId.current){setEnabled(false);setError('Audio could not start. '+errorMessage(e));}
    } finally { if(id===playId.current)setStarting(false); }
  }
  return <div className="sound-wrap" ref={root}><button ref={toggle} className={'sound-trigger ' + (enabled && !muted ? 'is-on':'')} onClick={() => setOpen(!open)} aria-expanded={open} aria-controls="sound-panel" aria-label="Sound controls">
    {enabled && !muted ? <AudioLines size={18}/> : <VolumeX size={18}/>}<span>{enabled && !muted ? 'Sound on':'Sound off'}</span></button>
    {open && <section className="sound-panel" id="sound-panel" aria-label="Sound controls"><div className="sound-heading"><h3>Sound & atmosphere</h3><button className="icon-button" aria-label="Close sound controls" onClick={() => {setOpen(false);toggle.current?.focus();}}><X size={17}/></button></div>
      <button className="sound-switch" disabled={starting} onClick={activate} role="switch" aria-checked={enabled}><span>Enable atmosphere</span><span className={'switch-track ' + (enabled?'on':'')}><i/></span></button>
      {['Restaurant ambience','Classical music'].map((label,i) => <label className="volume" key={label}><span>{i ? <Music2 size={16}/> : <Volume2 size={16}/>} {label}<output>{levels[i]}%</output></span><input aria-label={label + ' volume'} type="range" min="0" max="100" value={levels[i]} onChange={e => setLevels(prev => i ? [prev[0],Number(e.target.value)] : [Number(e.target.value),prev[1]])}/></label>)}
      <button className="text-button" onClick={() => setMuted(!muted)} aria-pressed={muted}>{muted ? <Check size={15}/> : <VolumeX size={15}/>} {muted ? 'Unmute all':'Mute all'}</button>
      {error && <p className="form-error" role="alert">{error}</p>}</section>}</div>;
}
