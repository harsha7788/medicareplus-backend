package com.medicareplus.config;

import org.hibernate.dialect.MySQLDialect;

/**
 * MySQL dialect for TiDB Cloud. TiDB does not support "FOR UPDATE OF <alias>",
 * so row locks are written as a plain "FOR UPDATE". Used only on the cloud.
 */
public class TiDbDialect extends MySQLDialect {

    @Override
    public String getForUpdateString(String aliases) {
        return getForUpdateString();
    }
}
