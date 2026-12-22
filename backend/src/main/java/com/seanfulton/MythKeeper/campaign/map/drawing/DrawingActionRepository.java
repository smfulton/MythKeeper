package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.user.entity.User;

public interface DrawingActionRepository extends JpaRepository<DrawingAction, Long> {

    /** The next one to undo. */
    Optional<DrawingAction> findFirstByMapAndUserAndUndoneFalseOrderByIdDesc(CampaignMap map, User user);

    /** The next one to redo. */
    Optional<DrawingAction> findFirstByMapAndUserAndUndoneTrueOrderByIdAsc(CampaignMap map, User user);

    boolean existsByMapAndUserAndUndone(CampaignMap map, User user, boolean undone);

    /** Whoever does something new can't redo what they undid before. */
    @Modifying(flushAutomatically = true)
    @Query("delete from DrawingAction a where a.map = :map and a.user = :user and a.undone = true")
    void deleteUndone(@Param("map") CampaignMap map, @Param("user") User user);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            delete from map_drawing_action where map_id = :map and user_id = :user and id not in (
                select id from map_drawing_action where map_id = :map and user_id = :user order by id desc limit :kept)""", nativeQuery = true)
    void deleteOld(@Param("map") Long map, @Param("user") Long user, @Param("kept") int kept);
}
