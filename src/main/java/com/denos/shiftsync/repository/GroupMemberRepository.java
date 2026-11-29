package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.FriendGroup;
import com.denos.shiftsync.entity.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    boolean existsByGroupIdAndUserId(Long groupId, Long userId);

    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);

    /** Все участники группы вместе с данными пользователей (одним запросом), по порядку вступления. */
    @Query("""
            select gm from GroupMember gm
            join fetch gm.user
            where gm.group.id = :groupId
            order by gm.joinedAt
            """)
    List<GroupMember> findAllByGroupIdWithUser(@Param("groupId") Long groupId);

    /** Группы, в которых состоит пользователь (владелец подгружается тем же запросом). */
    @Query("""
            select g from FriendGroup g
            join fetch g.owner
            where g.id in (select gm.group.id from GroupMember gm where gm.user.id = :userId)
            order by g.createdAt desc
            """)
    List<FriendGroup> findGroupsByUserId(@Param("userId") Long userId);
}
