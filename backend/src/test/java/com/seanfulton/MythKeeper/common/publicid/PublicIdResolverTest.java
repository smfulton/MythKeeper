package com.seanfulton.MythKeeper.common.publicid;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;

/** Deliberately not transactional: path variables are resolved before any service opens a transaction. */
@SpringBootTest
class PublicIdResolverTest {

    @Autowired
    private PublicIdResolver resolver;

    @Test
    void unknownIds_areFoundMissing_withoutATransaction() {
        assertEquals(PublicIdResolver.UNKNOWN, resolver.resolve(Campaign.class, PublicIds.newId()));
        assertEquals(PublicIdResolver.UNKNOWN, resolver.resolve(Campaign.class, "14"));
    }
}
