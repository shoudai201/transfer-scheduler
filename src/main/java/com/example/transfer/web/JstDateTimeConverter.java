package com.example.transfer.web;

import com.example.transfer.common.SystemClock;
import jakarta.faces.component.UIComponent;
import jakarta.faces.context.FacesContext;
import jakarta.faces.convert.Converter;
import jakarta.faces.convert.FacesConverter;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 日時（OffsetDateTime）を Asia/Tokyo の「yyyy/MM/dd HH:mm:ss」で表示する（表示専用）。
 * 標準の f:convertDateTime は OffsetDateTime に timeZone を適用しないため、DB から UTC で読んだ値がずれて表示される。
 */
@FacesConverter("jstDateTime")
public class JstDateTimeConverter implements Converter<OffsetDateTime> {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");

    @Override
    public OffsetDateTime getAsObject(FacesContext context, UIComponent component, String value) {
        throw new UnsupportedOperationException("表示専用です");
    }

    @Override
    public String getAsString(FacesContext context, UIComponent component, OffsetDateTime value) {
        return value == null ? "" : SystemClock.toLocalZone(value).format(FORMAT);
    }
}
