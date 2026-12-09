package com.example.furikomi.api;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/** 外部 API（SPEC 8章）。ベースパス /furikomi/api/v1。 */
@ApplicationPath("/api/v1")
public class RestApplication extends Application {
}
