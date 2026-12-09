package com.example.furikomi.common;

import jakarta.persistence.OptimisticLockException;

/** 例外の判定ユーティリティ。 */
public final class Exceptions {

    private Exceptions() {
    }

    /**
     * 楽観ロックの競合による失敗か（EJBException 等に包まれていても原因をたどって判定する）。
     * JPA 実装固有の例外クラスは参照せず、名前で判定する。
     */
    public static boolean isOptimisticLockFailure(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
            if (c instanceof OptimisticLockException) {
                return true;
            }
            String name = c.getClass().getSimpleName();
            if (name.contains("StaleObjectState") || name.contains("StaleState") || name.contains("OptimisticLock")) {
                return true;
            }
        }
        return false;
    }

    /** 原因をたどって BusinessException を探す。 */
    public static BusinessException findBusinessException(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
            if (c instanceof BusinessException be) {
                return be;
            }
        }
        return null;
    }
}
