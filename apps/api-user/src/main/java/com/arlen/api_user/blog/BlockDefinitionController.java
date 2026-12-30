package com.arlen.api_user.blog;

import com.arlen.persistence.entity.BlockDefinition;
import com.arlen.persistence.enums.DesignBlockType;
import com.arlen.persistence.repository.BlockDefinitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class BlockDefinitionController {
    private final BlockDefinitionRepository definitions;

    public record Option(String code, int version, DesignBlockType rendererType, String name,
                         String category, String description, String icon, int sortOrder,
                         boolean allowChildren, Map<String, Object> defaultLayout,
                         Map<String, Object> defaultProps, Map<String, Object> propsSchema) {
        static Option from(BlockDefinition d) {
            BlockPropsValidator.validate(d.getDefaultProps(), d.getPropsSchema());
            return new Option(d.getCode(), d.getVersion(), d.getRendererType(), d.getName(),
                    d.getCategory(), d.getDescription(), d.getIcon(), d.getSortOrder(),
                    d.isAllowChildren(), d.getDefaultLayout(), d.getDefaultProps(), d.getPropsSchema());
        }
    }

    @GetMapping("/block-definitions")
    public List<Option> list() {
        return definitions.findAllByActiveTrueOrderBySortOrderAscCodeAsc().stream().map(Option::from).toList();
    }
}
