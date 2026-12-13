/**
 * Integração com a Meta: cliente da Graph API, webhook e conta conectada. Único módulo que conhece a Meta.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"tenancy", "jobs"})
package com.syncforge.automation.meta;
