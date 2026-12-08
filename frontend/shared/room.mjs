// Seats are listed clockwise around each table. Coordinates refer to the uncropped artwork.
export const tables = [
  { id: 1, name: 'The reading table', points: [[42.0,61.0],[58.6,61.0],[66.3,72.2],[34.6,72.2]] },
  { id: 2, name: 'The staircase alcove', points: [[4.0,66.3],[19.6,65.0]] },
  { id: 3, name: 'The window table', points: [[81.8,61.2],[94.1,67.8],[78.4,68.3]] }
];
export const seats = tables.flatMap(table => table.points.map(([x,y], i) => ({
  id: table.id + '-' + (i + 1), tableId: table.id, number: i + 1, x, y
})));
export const seatById = id => seats.find(seat => seat.id === id);
export const maxParty = Math.max(...tables.map(table => table.points.length));
export const tableNumber = id => String(id).padStart(2, '0');

export function seatBlocks(anchor, count, status) {
  const seat = seatById(anchor);
  if (!seat) return [];
  const table = tables.find(t => t.id === seat.tableId);
  const row = seats.filter(s => s.tableId === seat.tableId);
  if (!Number.isInteger(count) || count < 1 || count > table.points.length) return [];
  const results = [];
  for (let shift = 0; shift < count; shift++) {
    const group = Array.from({ length: count }, (_, n) => row[(seat.number - 1 - shift + n + row.length) % row.length].id);
    if (group.every(id => status[id] === 'available') && !results.some(existing => group.every(id => existing.includes(id)))) results.push(group);
  }
  return results;
}

export function validBlock(ids) {
  if (!Array.isArray(ids) || ids.length === 0 || new Set(ids).size !== ids.length) return false;
  const emptyRoom = Object.fromEntries(seats.map(s => [s.id, 'available']));
  return seatBlocks(ids[0], ids.length, emptyRoom).some(group => group.every(id => ids.includes(id)));
}
