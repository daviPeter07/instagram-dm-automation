package com.syncforge.automation.meta;

import com.syncforge.automation.tenancy.TenantId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Conta do Instagram e os posts dela, para os outros módulos. */
public interface MediaCatalog {

    Optional<ConnectedAccount> findAccount(TenantId tenantId);

    /** Posts que ainda existem no Instagram, do mais novo para o mais antigo. */
    List<InstagramPost> findPosts(TenantId tenantId);

    /** Quais destes posts são da conta, incluindo os que já foram apagados no Instagram. */
    Set<String> findKnownMediaIds(TenantId tenantId, Collection<String> mediaIds);

    /** Pede uma nova busca de posts em segundo plano. */
    void requestSync(TenantId tenantId);
}
