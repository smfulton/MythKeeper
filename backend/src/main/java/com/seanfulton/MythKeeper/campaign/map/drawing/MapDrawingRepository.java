package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.user.entity.User;

public interface MapDrawingRepository extends JpaRepository<MapDrawing, Long> {

    /** What is on the map now, the oldest first (and so at the bottom). */
    @EntityGraph(attributePaths = "author")
    List<MapDrawing> findByMapAndStateIsNotNullOrderByIdAsc(CampaignMap map);

    /** What players can only partly see while the fog is on. */
    @EntityGraph(attributePaths = "author")
    List<MapDrawing> findByMapAndStateIsNotNullAndByGmTrueAndGmOnlyFalseOrderByIdAsc(CampaignMap map);

    int countByMapAndStateIsNotNull(CampaignMap map);

    int countByMapAndAuthorAndStateIsNotNull(CampaignMap map, User author);

    /** Erased, and no undo can bring it back any more. */
    @Modifying(flushAutomatically = true)
    @Query("delete from MapDrawing d where d.map = :map and d.state is null and not exists (select 1 from DrawingStep s where s.drawing = d)")
    void deleteForgotten(@Param("map") CampaignMap map);
}
