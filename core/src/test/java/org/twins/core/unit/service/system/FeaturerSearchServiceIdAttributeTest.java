package org.twins.core.unit.service.system;

import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.Metamodel;
import jakarta.persistence.metamodel.SingularAttribute;
import jakarta.persistence.metamodel.Type;
import org.cambium.featurer.dao.FeaturerEntity;
import org.cambium.featurer.dao.FeaturerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.service.system.FeaturerSearchService;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regression: FeaturerEntity has an Integer id, while the base search requested the id from the
 * metamodel as UUID, so POST /private/featurer/search/v1 failed with HTTP 500
 * (IllegalArgumentException: Attribute [FeaturerEntity#id : Integer] not castable to requested type [UUID]).
 */
class FeaturerSearchServiceIdAttributeTest extends BaseUnitTest {

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void entityIdAttribute_usesIdTypeFromMetamodel() {
        EntityManager entityManager = mock(EntityManager.class);
        Metamodel metamodel = mock(Metamodel.class);
        EntityType<FeaturerEntity> entityType = mock(EntityType.class);
        Type idType = mock(Type.class);
        SingularAttribute idAttribute = mock(SingularAttribute.class);
        when(entityManager.getMetamodel()).thenReturn(metamodel);
        when(metamodel.entity(FeaturerEntity.class)).thenReturn(entityType);
        when(entityType.getIdType()).thenReturn(idType);
        when(idType.getJavaType()).thenReturn(Integer.class);
        when(entityType.getId(Integer.class)).thenReturn(idAttribute);

        FeaturerSearchService service = new FeaturerSearchService(mock(FeaturerRepository.class));
        ReflectionTestUtils.setField(service, "entityManager", entityManager);

        Object resolved = ReflectionTestUtils.invokeMethod(service, "entityIdAttribute");

        assertSame(idAttribute, resolved);
        verify(entityType).getId(Integer.class);
    }
}
