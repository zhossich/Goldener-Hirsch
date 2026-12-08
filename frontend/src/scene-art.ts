// Silhouettes follow the visible upholstery in the 1080 × 540 reference frame.
// The same cover rectangle positions both the photograph and these targets.
export const chairOutlines: Record<string, string> = {
  '1-1': '420,321 429,316 478,315 488,319 489,339 425,342',
  '1-2': '596,321 607,315 648,315 663,320 659,341 597,340',
  '1-3': '617,413 637,403 668,403 684,370 710,343 741,335 750,339 730,429 723,443 618,441',
  '1-4': '336,339 345,335 377,343 395,366 408,402 437,403 464,413 466,437 361,442 351,414',
  '2-1': '18,328 28,326 50,331 65,349 72,375 95,377 110,384 107,398 44,401',
  '2-2': '148,377 178,373 191,340 204,325 229,320 235,323 218,388 152,396',
  '3-1': '852,320 866,316 896,316 910,322 913,338 867,341',
  '3-2': '952,381 978,375 988,343 1000,331 1034,325 1042,329 1029,399 950,400',
  '3-3': '819,326 827,324 853,332 869,353 876,374 899,375 914,383 914,397 838,399'
};

export const lowerCushions:Record<string,string> = {
  '1-1': '422,382 435,374 489,374 503,380 503,397 425,400',
  '1-2': '584,383 597,374 651,375 664,381 660,399 585,400',
  '3-1': '868,365 880,359 907,360 919,366 921,374 875,374'
};

export const viewpoints = {
  reading: { file:'seated-salon', ratio:1.78, menu:[58,78], lamp:[26,49], vertical:.72 },
  staircase: { file:'seated-salon', ratio:1.78, menu:[58,78], lamp:[26,49], vertical:.72 },
  reverse: { file:'seated-salon', ratio:1.78, menu:[58,78], lamp:[26,49], vertical:.72 },
  window: { file:'seated-window', ratio:1.5, menu:[63,79.5], lamp:[25,38], vertical:.84 }
};

export type ViewKey = keyof typeof viewpoints;
type SeatCamera = { view:ViewKey; framing:number; heading:number };
export const seatCameras:Record<string,SeatCamera> = {
  '1-1': {view:'reverse',framing:.40,heading:-.85},
  '1-2': {view:'reverse',framing:.62,heading:.75},
  '1-3': {view:'reading',framing:.64,heading:.9},
  '1-4': {view:'reading',framing:.40,heading:-.8},
  '2-1': {view:'staircase',framing:.40,heading:-.7},
  '2-2': {view:'staircase',framing:.68,heading:.85},
  '3-1': {view:'reverse',framing:.70,heading:1},
  '3-2': {view:'window',framing:.58,heading:.65},
  '3-3': {view:'window',framing:.39,heading:-.85}
};
