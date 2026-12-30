package com.arlen.api_user.blog;

import com.arlen.api_user.blog.dto.block.DesignBlockDto;
import com.arlen.persistence.entity.BlockDefinition;
import com.arlen.persistence.repository.BlockDefinitionRepository;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.design.DesignErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
class BlockDefinitionValidator {
    private final BlockDefinitionRepository repository;

    private record Key(String code, int version) {
        static Key of(DesignBlockDto block) {
            return new Key(block.resolvedCode(), block.resolvedVersion());
        }
    }

    void validate(Map<String, DesignBlockDto> blocks, Supplier<List<DesignBlockDto>> previous) {
        var definitions = load(blocks.values());
        Map<String, DesignBlockDto> existing = null;
        for (var block : blocks.values()) {
            BlockDefinition definition = definitionFor(block, definitions);
            var parent = blocks.get(block.parentKey());
            boolean forbiddenParent = parent != null && !definitionFor(parent, definitions).isAllowChildren();
            boolean invalidProps = !BlockPropsValidator.matches(block.props(), definition.getPropsSchema());
            if (definition.isActive() && !forbiddenParent && !invalidProps) continue;

            // Only exceptional cases need the previous JSON. Never trust client claims of previous use.
            if (existing == null) {
                existing = previous.get().stream().collect(Collectors.toMap(DesignBlockDto::key, b -> b));
            }
            var old = existing.get(block.key());
            boolean retained = old != null && old.type() == block.type() && Key.of(old).equals(Key.of(block));
            if (!definition.isActive() && !retained) {
                throw new ApiException(DesignErrorCode.INACTIVE_BLOCK_DEFINITION);
            }
            if (invalidProps && (!retained || !old.props().equals(block.props()))) {
                throw new ApiException(DesignErrorCode.INVALID_BLOCK_PROPS);
            }
            if (forbiddenParent) {
                var oldParent = existing.get(parent.key());
                if (!retained || !parent.key().equals(old.parentKey()) || oldParent == null
                        || !Key.of(parent).equals(Key.of(oldParent))) {
                    throw new ApiException(DesignErrorCode.BLOCK_CHILDREN_NOT_ALLOWED);
                }
            }
        }
    }

    void validatePublishedVersions(List<DesignBlockDto> blocks) {
        var definitions = load(blocks);
        for (var block : blocks) definitionFor(block, definitions);
    }

    private Map<Key, BlockDefinition> load(Collection<DesignBlockDto> blocks) {
        if (blocks.isEmpty()) return Map.of();
        var codes = blocks.stream().map(DesignBlockDto::resolvedCode).collect(Collectors.toSet());
        return repository.findAllByCodeIn(codes).stream().collect(Collectors.toMap(
                d -> new Key(d.getCode(), d.getVersion()), d -> d));
    }

    private BlockDefinition definitionFor(DesignBlockDto block, Map<Key, BlockDefinition> definitions) {
        var definition = definitions.get(Key.of(block));
        if ((block.definitionCode() == null) != (block.definitionVersion() == null)
                || definition == null || definition.getRendererType() != block.type()) {
            throw new ApiException(DesignErrorCode.INVALID_BLOCK_DEFINITION);
        }
        return definition;
    }
}
