package com.example.transfer.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * DAO の基底。EntityManager を直接使うのは repository パッケージだけ。
 * 結合テストでは Java SE の EntityManager を渡して生成する。
 */
public abstract class JpaRepository {

    @PersistenceContext(unitName = "transfer")
    protected EntityManager em;

    protected JpaRepository() {
        // CDI 用
    }

    protected JpaRepository(EntityManager em) {
        this.em = em;
    }

    /** 保留中の変更を DB に反映する（楽観ロック競合をこの時点で検出するため）。 */
    public void flush() {
        em.flush();
    }

    /** LIKE 検索用に % と _ をエスケープする（エスケープ文字は \）。 */
    protected static String likeContains(String value) {
        String escaped = value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
