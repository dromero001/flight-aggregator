import { useSearchParams } from 'react-router';
import { localToday } from './days';
import { FilterBar } from './FilterBar';
import { PriceStrip } from './PriceStrip';
import { ResultsList } from './ResultsList';
import styles from './SearchPage.module.css';
import {
  dayFreeFilters,
  parseSearch,
  toSearchParams,
  type SearchFilters,
  type SortOrder,
} from './searchParams';
import { SortTabs } from './SortTabs';
import { useSearchResets } from './useItinerarySearch';

export function SearchPage() {
  const { retryIfFailed } = useSearchResets();
  const [params, setParams] = useSearchParams();
  const today = localToday();
  const { criteria, errors } = parseSearch(params, today);
  const valid = Object.keys(errors).length === 0;

  function search(filters: SearchFilters) {
    const next = toSearchParams({ ...filters, sort: criteria.sort });
    if (next.toString() === toSearchParams(criteria).toString()) {
      // The search already shown: no new history entry, which Back would seem to ignore.
      retryIfFailed(criteria);
      return;
    }
    setParams(next);
  }

  function sortBy(sort: SortOrder) {
    setParams(toSearchParams({ ...criteria, sort }));
  }

  return (
    <div className={styles.page}>
      <h1>Find flights</h1>
      <FilterBar criteria={criteria} today={today} errors={errors} onSubmit={search} />
      <SortTabs value={criteria.sort} onChange={sortBy} />
      {valid && criteria.departureDate && (
        <PriceStrip
          filters={dayFreeFilters(criteria)}
          chosen={criteria.departureDate}
          today={today}
          onPick={(departureDate) => {
            setParams(toSearchParams({ ...criteria, departureDate }));
          }}
        />
      )}
      {/* The API would reject an invalid filter; its field error already says why. */}
      <ResultsList criteria={criteria} enabled={valid} />
    </div>
  );
}
