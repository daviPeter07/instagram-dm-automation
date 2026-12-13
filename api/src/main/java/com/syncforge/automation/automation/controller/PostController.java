package com.syncforge.automation.automation.controller;

import com.syncforge.automation.automation.dto.PostsResponse;
import com.syncforge.automation.automation.usecase.ListPostsUseCase;
import com.syncforge.automation.meta.MediaCatalog;
import com.syncforge.automation.tenancy.TenantResolver;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/posts")
class PostController {

    private final TenantResolver tenants;
    private final ListPostsUseCase listPosts;
    private final MediaCatalog catalog;

    PostController(TenantResolver tenants, ListPostsUseCase listPosts, MediaCatalog catalog) {
        this.tenants = tenants;
        this.listPosts = listPosts;
        this.catalog = catalog;
    }

    @GetMapping
    PostsResponse list() {
        return listPosts.execute(tenants.current());
    }

    @PostMapping("/sync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void sync() {
        catalog.requestSync(tenants.current());
    }
}
