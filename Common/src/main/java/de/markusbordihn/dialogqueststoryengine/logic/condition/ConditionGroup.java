/*
 * Copyright 2025 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.dialogqueststoryengine.logic.condition;

import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record ConditionGroup(GroupOperator operator, List<Condition> members) implements Condition {

  public static final ConditionGroup ALWAYS_TRUE = new ConditionGroup(GroupOperator.ALL, List.of());
  public static final ConditionGroup ALWAYS_FALSE =
      new ConditionGroup(GroupOperator.ANY, List.of());

  public ConditionGroup {
    members = List.copyOf(members);
  }

  public boolean isUnconditional() {
    return this.operator == GroupOperator.ALL
        && this.members.stream()
            .allMatch(member -> member instanceof ConditionGroup group && group.isUnconditional());
  }

  public Stream<Condition> leafConditions() {
    return this.members.stream().flatMap(ConditionGroup::leafConditionsOf);
  }

  public static Stream<Condition> leafConditionsOf(Condition condition) {
    if (condition instanceof ConditionGroup group) {
      return group.leafConditions();
    }

    return Stream.of(condition);
  }

  @Override
  public Set<StateDependency> dependencies() {
    return this.leafConditions()
        .flatMap(condition -> condition.dependencies().stream())
        .collect(Collectors.toUnmodifiableSet());
  }

  @Override
  public boolean evaluate(ConditionContext conditionContext) {
    return switch (this.operator) {
      case ALL -> this.members.stream().allMatch(condition -> condition.evaluate(conditionContext));
      case ANY -> this.members.stream().anyMatch(condition -> condition.evaluate(conditionContext));
    };
  }
}
