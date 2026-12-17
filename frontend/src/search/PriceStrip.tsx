import { localDate, price } from '../itinerary/format';
import { firstDayAround } from './days';
import styles from './PriceStrip.module.css';
import type { SearchFilters } from './searchParams';
import { usePriceCalendar } from './usePriceCalendar';

interface PriceStripProps {
  filters: SearchFilters;
  chosen: string;
  today: string;
  onPick: (day: string) => void;
}

/**
 * Seven days around the chosen one with their lowest price (session 11, Q6): a day with flights
 * searches that day when clicked; a day without shows "—". Nothing shows while it loads or when it
 * fails: the strip never stands in the search's way.
 */
export function PriceStrip({ filters, chosen, today, onPick }: PriceStripProps) {
  const { data: days } = usePriceCalendar(filters, firstDayAround(chosen, today));
  if (!days) return null;
  return (
    <nav aria-label="Prices by day" className={styles.strip}>
      <ul className={styles.days}>
        {days.map(({ date, lowestPrice }) => {
          const label = localDate(`${date}T00:00`);
          const current = date === chosen ? 'date' : undefined;
          return (
            <li key={date} className={styles.day}>
              {lowestPrice ? (
                <button
                  type="button"
                  className={styles.choice}
                  aria-current={current}
                  onClick={() => {
                    onPick(date);
                  }}
                >
                  <span>{label}</span>
                  <span className={styles.price}>{price(lowestPrice.amount)}</span>
                </button>
              ) : (
                <span className={styles.empty} aria-current={current}>
                  <span>{label}</span>
                  <span className={styles.price}>
                    <span aria-hidden="true">—</span>
                    <span className="visually-hidden">no flights</span>
                  </span>
                </span>
              )}
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
