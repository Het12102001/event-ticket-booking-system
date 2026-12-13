export function canBook(event, now) {
  return event.seatsAvailable > 0 && Date.parse(event.dateTime) > now;
}

export function canCancel(booking, now) {
  return booking.status === 'CONFIRMED' && Date.parse(booking.eventDateTime) > now;
}

export function ticketQuantity(value, available) {
  const quantity = Number(value);
  const limit = Math.min(available, 2147483647);
  if (!Number.isInteger(quantity) || quantity < 1 || quantity > limit) {
    throw new Error(`Enter a whole number from 1 to ${limit}.`);
  }
  return quantity;
}
