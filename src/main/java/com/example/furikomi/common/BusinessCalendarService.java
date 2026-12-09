package com.example.furikomi.common;

import com.example.furikomi.domain.BusinessCalendarDay;
import com.example.furikomi.repository.MasterRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * 営業日の判定（BUSINESS_CALENDAR マスタを使う）。土日判定を他で自前で書かず、必ずここを使う。
 * カレンダーにない日付は非営業日として扱う（DECISIONS.md D15）。
 * マスタは初回利用時に読み込んでキャッシュする。
 */
@ApplicationScoped
public class BusinessCalendarService {

    private static final Logger LOG = Logger.getLogger(BusinessCalendarService.class.getName());

    private MasterRepository masterRepository;

    private volatile NavigableMap<LocalDate, Boolean> calendar;

    protected BusinessCalendarService() {
        // CDI 用
    }

    @Inject
    public BusinessCalendarService(MasterRepository masterRepository) {
        this.masterRepository = masterRepository;
    }

    private NavigableMap<LocalDate, Boolean> calendar() {
        NavigableMap<LocalDate, Boolean> c = calendar;
        if (c == null) {
            synchronized (this) {
                if (calendar == null) {
                    TreeMap<LocalDate, Boolean> loaded = new TreeMap<>();
                    for (BusinessCalendarDay d : masterRepository.findCalendar()) {
                        loaded.put(d.getDate(), d.isBusinessDay());
                    }
                    calendar = loaded;
                }
                c = calendar;
            }
        }
        return c;
    }

    public boolean isBusinessDay(LocalDate date) {
        Boolean business = calendar().get(date);
        if (business == null) {
            LOG.warning(() -> "営業日カレンダーに日付がありません: " + date);
            return false;
        }
        return business;
    }

    /** date の翌日以降で最初の営業日。カレンダーの範囲外なら null。 */
    public LocalDate nextBusinessDay(LocalDate date) {
        for (Map.Entry<LocalDate, Boolean> e : calendar().tailMap(date, false).entrySet()) {
            if (e.getValue()) {
                return e.getKey();
            }
        }
        return null;
    }

    /** カレンダーのキャッシュを捨てる（マスタを更新したとき用）。 */
    public void reload() {
        calendar = null;
    }
}
