package com.stowa.FlareAPI.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bound from FLARE_ADMIN_EMAIL and FLARE_ADMIN_PASSWORD. */
@ConfigurationProperties("flare.admin")
record AdminProperties(String email, String password) {}
