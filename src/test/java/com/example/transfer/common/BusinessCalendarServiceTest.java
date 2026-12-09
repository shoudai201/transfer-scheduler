package com.example.transfer.common;

import com.example.transfer.domain.BusinessCalendarDay;
import com.example.transfer.repository.MasterRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BusinessCalendarServiceTest {

    /** 2026-12-28〜2027-01-08 のカレンダー（12/31〜1/3 年末年始、土日）。 */
    private static BusinessCalendarService service() {
        Set<LocalDate> holidays = Set.of(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 3));
        List<BusinessCalendarDay> days = new ArrayList<>();
        for (LocalDate d = LocalDate.of(2026, 12, 28); !d.isAfter(LocalDate.of(2027, 1, 8)); d = d.plusDays(1)) {
            boolean weekend = d.getDayOfWeek().getValue() >= 6;
            days.add(new BusinessCalendarDay(d, !weekend && !holidays.contains(d), null));
        }
        MasterRepository repo = mock(MasterRepository.class);
        when(repo.findCalendar()).thenReturn(days);
        return new BusinessCalendarService(repo);
    }

    @Test
    void 平日は営業日_年末年始と土日は非営業日() {
        BusinessCalendarService s = service();
        assertThat(s.isBusinessDay(LocalDate.of(2026, 12, 30))).isTrue();
        assertThat(s.isBusinessDay(LocalDate.of(2026, 12, 31))).isFalse();
        assertThat(s.isBusinessDay(LocalDate.of(2027, 1, 3))).isFalse();
        assertThat(s.isBusinessDay(LocalDate.of(2027, 1, 4))).isTrue();
        assertThat(s.isBusinessDay(LocalDate.of(2027, 1, 2))).isFalse();
    }

    @Test
    void 翌営業日は年末年始を飛ばす() {
        BusinessCalendarService s = service();
        assertThat(s.nextBusinessDay(LocalDate.of(2026, 12, 30))).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(s.nextBusinessDay(LocalDate.of(2026, 12, 28))).isEqualTo(LocalDate.of(2026, 12, 29));
    }

    @Test
    void カレンダーにない日付は非営業日() {
        BusinessCalendarService s = service();
        assertThat(s.isBusinessDay(LocalDate.of(2030, 1, 7))).isFalse();
        assertThat(s.nextBusinessDay(LocalDate.of(2027, 1, 8))).isNull();
    }
}
