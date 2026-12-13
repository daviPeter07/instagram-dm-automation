/**
 * O que vale para a aplicação inteira: tratamento de erros e configuração global. Não tem regra de negócio nem
 * depende de outro módulo. Aberto: os outros módulos usam qualquer subpasta dele.
 */
@org.springframework.modulith.ApplicationModule(type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package com.syncforge.automation.common;
