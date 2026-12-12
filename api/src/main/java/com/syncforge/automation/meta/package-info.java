/**
 * Integração com a Meta: cliente da Graph API, assinatura do webhook e renovação de token. Único módulo que conhece a Meta.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = "tenancy")
package com.syncforge.automation.meta;
