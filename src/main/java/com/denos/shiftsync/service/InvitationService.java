package com.denos.shiftsync.service;

import com.denos.shiftsync.dto.GroupResponse;
import com.denos.shiftsync.dto.InvitationResponse;
import com.denos.shiftsync.entity.GroupMember;
import com.denos.shiftsync.entity.GroupRole;
import com.denos.shiftsync.entity.Invitation;
import com.denos.shiftsync.entity.User;
import com.denos.shiftsync.exception.ApiException;
import com.denos.shiftsync.repository.GroupMemberRepository;
import com.denos.shiftsync.repository.InvitationRepository;
import com.denos.shiftsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class InvitationService {

    private static final Duration INVITATION_TTL = Duration.ofDays(7);

    private final InvitationRepository invitationRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    /** Создать приглашение может только владелец или администратор группы. */
    @Transactional
    public InvitationResponse create(Long groupId, Long userId) {
        GroupMember me = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Вы не участник этой группы"));
        if (me.getRole() == GroupRole.MEMBER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Приглашать могут только владелец и администраторы");
        }

        Invitation invitation = new Invitation();
        invitation.setGroup(me.getGroup());
        invitation.setCreatedBy(me.getUser());
        invitation.setCode(generateCode());
        invitation.setExpiresAt(Instant.now().plus(INVITATION_TTL));
        invitationRepository.save(invitation);

        return new InvitationResponse(invitation.getCode(), invitation.getExpiresAt());
    }

    /**
     * Вступление в группу по коду. Строка приглашения блокируется (SELECT ... FOR UPDATE),
     * поэтому при двух одновременных запросах с одним кодом успешным будет только один.
     */
    @Transactional
    public GroupResponse accept(String code, Long userId) {
        Invitation invitation = invitationRepository.findByCodeForUpdate(code)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Приглашение не найдено"));

        if (invitation.getUsedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Приглашение уже использовано");
        }
        Instant now = Instant.now();
        if (invitation.getExpiresAt().isBefore(now)) {
            throw new ApiException(HttpStatus.GONE, "Срок действия приглашения истёк");
        }
        Long groupId = invitation.getGroup().getId();
        if (memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Вы уже участник этой группы");
        }

        User user = userRepository.getReferenceById(userId);
        invitation.setUsedAt(now);
        invitation.setUsedBy(user);

        GroupMember member = new GroupMember();
        member.setGroup(invitation.getGroup());
        member.setUser(user);
        member.setRole(GroupRole.MEMBER);
        memberRepository.save(member);

        return GroupResponse.from(invitation.getGroup());
    }

    private String generateCode() {
        byte[] bytes = new byte[16];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
