const filterNames = ['name', 'venue', 'category', 'startDate', 'endDate', 'minPrice', 'maxPrice'];

export function prepareEventFilters(values) {
  const filters = {};
  for (const name of filterNames) {
    const value = values[name]?.trim();
    if (value) filters[name] = value;
  }

  const minPrice = filters.minPrice === undefined ? undefined : Number(filters.minPrice);
  const maxPrice = filters.maxPrice === undefined ? undefined : Number(filters.maxPrice);
  for (const price of [minPrice, maxPrice]) {
    if (price !== undefined && (!Number.isFinite(price) || price < 0)) {
      throw new Error('Enter prices as numbers that are at least zero.');
    }
  }
  if (minPrice !== undefined && maxPrice !== undefined && minPrice > maxPrice) {
    throw new Error('Minimum price must be less than or equal to maximum price.');
  }
  if (filters.startDate && filters.endDate && filters.startDate > filters.endDate) {
    throw new Error('Start date must be on or before end date.');
  }
  return filters;
}
