package com.syncforge.automation.meta.mapper;

import com.syncforge.automation.meta.ConnectedAccount;
import com.syncforge.automation.meta.InstagramPost;
import com.syncforge.automation.meta.client.GraphMedia;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.entity.InstagramMedia;
import org.springframework.stereotype.Component;

@Component
public class MediaMapper {

    public void copy(GraphMedia source, InstagramMedia target) {
        target.describe(source.caption(), source.mediaType(), source.permalink(), source.timestamp());
        target.changeImages(source.mediaUrl(), source.thumbnailUrl());
    }

    public InstagramPost toPost(InstagramMedia media) {
        return new InstagramPost(
                media.getMediaId(),
                media.getCaption(),
                media.getMediaType(),
                media.getImageUrl(),
                media.getPermalink(),
                media.getPublishedAt());
    }

    public ConnectedAccount toConnectedAccount(InstagramAccount account) {
        return new ConnectedAccount(
                account.getId(),
                account.getUsername(),
                account.isConnected(),
                account.getLastError(),
                account.getMediaSyncedAt());
    }
}
