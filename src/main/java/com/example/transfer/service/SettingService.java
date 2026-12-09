package com.example.transfer.service;

import com.example.transfer.domain.AppSetting;
import com.example.transfer.repository.MasterRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/** 設定値（APP_SETTING）の参照。 */
@ApplicationScoped
public class SettingService {

    /** 承認基準額の既定値（SPEC 5.2）。 */
    public static final long DEFAULT_APPROVAL_THRESHOLD = 1_000_000L;

    private MasterRepository masterRepository;

    protected SettingService() {
    }

    @Inject
    public SettingService(MasterRepository masterRepository) {
        this.masterRepository = masterRepository;
    }

    /** 承認基準額。この金額以上は承認必須。 */
    public long approvalThreshold() {
        return masterRepository.findSetting(AppSetting.APPROVAL_THRESHOLD)
                .map(String::strip)
                .map(Long::parseLong)
                .orElse(DEFAULT_APPROVAL_THRESHOLD);
    }
}
