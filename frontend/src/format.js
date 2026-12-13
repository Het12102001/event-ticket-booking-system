const schedule = new Intl.DateTimeFormat(undefined, {
  weekday: 'short', month: 'short', day: 'numeric', year: 'numeric',
  hour: 'numeric', minute: '2-digit', timeZoneName: 'short',
});
const price = new Intl.NumberFormat(undefined, {
  minimumFractionDigits: 2, maximumFractionDigits: 2,
});

export function formatSchedule(dateTime) {
  return schedule.format(new Date(dateTime));
}

export function formatPrice(amount) {
  return amount === 0 ? 'Free' : price.format(amount);
}
