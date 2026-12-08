import { useEffect, useRef, type ReactNode } from 'react';
import { X } from 'lucide-react';
export function Chair({size = 19}: {size?: number}) {
  return <svg width={size} height={size} aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="1.65" strokeLinecap="round" strokeLinejoin="round" viewBox="0 0 24 24"><path d="M6.5 11.8 6 5.7C5.9 4.7 6.6 4 7.7 4h8.6c1.1 0 1.8.7 1.7 1.7l-.5 6.1M5 12h14v3.7H5zM7 15.8 6 21m11-5.2 1 5.2M7.5 18.2h9"/></svg>;
}
export function StatusDot({state}: {state: string}) {return <span className={'status-dot ' + state} aria-hidden="true"/>;}
export function Dialog({title, caption, onClose, children, kind = ''}: {title: string; caption?: string; onClose: () => void; children: ReactNode; kind?: string}) {
  const ref = useRef<HTMLDivElement>(null);
  const closeRef = useRef(onClose);
  closeRef.current = onClose;
  useEffect(() => {
    const old = document.activeElement as HTMLElement | null;
    const root = ref.current!;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const closeButton = root.querySelector<HTMLButtonElement>('.drawer-close');
    closeButton?.focus({preventScroll:true});
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') { e.preventDefault(); closeRef.current(); }
      if (e.key !== 'Tab') return;
      const focusable = [...root.querySelectorAll<HTMLElement>('button:not(:disabled), input:not(:disabled), select:not(:disabled), textarea:not(:disabled), a[href], [tabindex="0"]')].filter(el => el.getClientRects().length);
      const first = focusable[0], last = focusable.at(-1);
      if (e.shiftKey && (document.activeElement === first || !root.contains(document.activeElement))) { e.preventDefault(); last?.focus(); }
      if (!e.shiftKey && (document.activeElement === last || !root.contains(document.activeElement))) { e.preventDefault(); first?.focus(); }
    }
    document.addEventListener('keydown',onKey);
    return () => { document.body.style.overflow = previousOverflow; document.removeEventListener('keydown',onKey); if (old?.isConnected) old.focus({preventScroll:true}); };
  },[]);
  return <div className="overlay"><button className="scrim" aria-label="Close panel" tabIndex={-1} onClick={onClose}/><div ref={ref} className={'drawer ' + kind} role="dialog" aria-modal="true" aria-labelledby="drawer-title">
    <div className="drawer-head"><div>{caption && <div className="eyebrow paper-kicker">{caption}</div>}<h2 id="drawer-title">{title}</h2></div><button className="icon-button drawer-close" aria-label="Close panel" onClick={onClose}><X size={19}/></button></div>
    {children}</div></div>;
}
