package com.denos.shiftsync.service;

import com.denos.shiftsync.dto.GroupDetailsResponse;
import com.denos.shiftsync.dto.GroupResponse;
import com.denos.shiftsync.dto.MemberResponse;
import com.denos.shiftsync.entity.FriendGroup;
import com.denos.shiftsync.entity.GroupMember;
import com.denos.shiftsync.entity.GroupRole;
import com.denos.shiftsync.exception.ApiException;
import com.denos.shiftsync.repository.FriendGroupRepository;
import com.denos.shiftsync.repository.GroupMemberRepository;
import com.denos.shiftsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GroupService {

    private final FriendGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;

    /** Создаёт группу; создатель становится её владельцем и первым участником (в одной транзакции). */
    @Transactional
    public GroupResponse create(Long userId, String name) {
        FriendGroup group = new FriendGroup();
        group.setName(name.trim());
        group.setOwner(userRepository.getReferenceById(userId));
        groupRepository.save(group);

        GroupMember owner = new GroupMember();
        owner.setGroup(group);
        owner.setUser(group.getOwner());
        owner.setRole(GroupRole.OWNER);
        memberRepository.save(owner);

        return GroupResponse.from(group);
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> listForUser(Long userId) {
        return memberRepository.findGroupsByUserId(userId).stream()
                .map(GroupResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupDetailsResponse getDetails(Long groupId, Long userId) {
        GroupMember me = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Вы не участник этой группы"));
        FriendGroup group = me.getGroup();

        List<MemberResponse> members = memberRepository.findAllByGroupIdWithUser(groupId).stream()
                .map(m -> new MemberResponse(
                        m.getUser().getId(), m.getUser().getDisplayName(), m.getRole(), m.getJoinedAt()))
                .toList();

        return new GroupDetailsResponse(
                group.getId(), group.getName(), group.getOwner().getId(), group.getCreatedAt(), members);
    }
}
