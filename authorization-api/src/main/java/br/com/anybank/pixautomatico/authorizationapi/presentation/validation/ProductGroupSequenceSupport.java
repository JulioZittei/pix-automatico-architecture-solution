package br.com.anybank.pixautomatico.authorizationapi.presentation.validation;

import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ProductGroupSequenceSupport {

    public static final String PRODUCT_TYPE_HEADER = "X-Product-Type";

    private static final Map<ProductType, Class<?>> GROUP_BY_PRODUCT = Map.of(
            ProductType.PIX_AUTOMATICO, PixAutomaticoGroup.class,
            ProductType.DDA, DdaGroup.class,
            ProductType.SEGURO, SeguroGroup.class,
            ProductType.EMPRESTIMO, EmprestimoGroup.class
    );

    private ProductGroupSequenceSupport() {
    }

    public static List<Class<?>> resolveGroups(Class<?> beanClass, Object beanInstance) {
        List<Class<?>> groups = new ArrayList<>();
        groups.add(beanClass);
        if (beanInstance == null) {
            return groups;
        }
        Class<?> productGroup = resolveActiveProductGroup();
        if (productGroup != null) {
            groups.add(productGroup);
        }
        return groups;
    }

    private static Class<?> resolveActiveProductGroup() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return PixAutomaticoGroup.class;
        }
        HttpServletRequest request = servletAttributes.getRequest();
        String rawHeader = request.getHeader(PRODUCT_TYPE_HEADER);
        if (rawHeader == null || rawHeader.isBlank()) {
            return PixAutomaticoGroup.class;
        }
        try {
            ProductType productType = ProductType.fromHeader(rawHeader);
            return GROUP_BY_PRODUCT.get(productType);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
