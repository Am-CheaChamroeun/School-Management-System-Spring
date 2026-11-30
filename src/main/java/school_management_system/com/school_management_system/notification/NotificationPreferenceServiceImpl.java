package school_management_system.com.school_management_system.notification;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

@Service
public class NotificationPreferenceServiceImpl implements NotificationPreferenceService {

    private final NotificationPreferenceRepository repository;
    private final CurrentUserProvider currentUserProvider;

    public NotificationPreferenceServiceImpl(
            NotificationPreferenceRepository repository, CurrentUserProvider currentUserProvider) {
        this.repository = repository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PreferenceItem> getOwn() {
        Map<NotificationCategory, NotificationPreference> saved = repository
                .findByUserId(currentUserProvider.getPrincipal().getId()).stream()
                .collect(Collectors.toMap(NotificationPreference::getCategory, Function.identity()));
        return Arrays.stream(NotificationCategory.values())
                .map(category -> {
                    NotificationPreference preference = saved.get(category);
                    return preference == null
                            ? new PreferenceItem(category, true, true)
                            : new PreferenceItem(category, preference.isInApp(), preference.isEmail());
                })
                .toList();
    }

    @Override
    @Transactional
    public List<PreferenceItem> updateOwn(PreferencesRequest request) {
        Long userId = currentUserProvider.getPrincipal().getId();
        if (request.preferences().stream().map(PreferenceItem::category).distinct().count()
                != request.preferences().size()) {
            throw ApiException.badRequest("List each category once");
        }
        // A fixed order keeps two simultaneous saves from deadlocking.
        request.preferences().stream()
                .sorted(Comparator.comparing(PreferenceItem::category))
                .forEach(item -> repository.put(userId, item.category().name(), item.inApp(), item.email()));
        return getOwn();
    }
}
