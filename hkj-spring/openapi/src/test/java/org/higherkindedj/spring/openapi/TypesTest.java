// Copyright (c) 2025 - 2026 Magnus Smith
// Licensed under the MIT License. See LICENSE.md in the project root for license information.
package org.higherkindedj.spring.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.type.TypeFactory;
import io.swagger.v3.core.util.Json;
import java.lang.reflect.Type;
import java.util.List;
import org.higherkindedj.hkt.either.Either;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;

@DisplayName("Types")
class TypesTest {

  private final TypeFactory types = Json.mapper().getTypeFactory();

  @Test
  @DisplayName("Reads a reflective type as Spring does")
  void reflectiveType() {
    ResolvableType listOfStrings = ResolvableType.forClassWithGenerics(List.class, String.class);

    assertThat(Types.resolvable(listOfStrings.getType()).toString())
        .isEqualTo(listOfStrings.toString());
    assertThat(Types.resolvable(String.class).resolve()).isEqualTo(String.class);
  }

  @Test
  @DisplayName("Reads a Jackson JavaType with its type arguments")
  void javaType() {
    JavaType either =
        types.constructParametricType(
            Either.class,
            types.constructType(String.class),
            types.constructCollectionType(List.class, Integer.class));

    ResolvableType read = Types.resolvable(either);

    assertThat(read.resolve()).isEqualTo(Either.class);
    assertThat(read.getGeneric(0).resolve()).isEqualTo(String.class);
    assertThat(read.getGeneric(1).resolve()).isEqualTo(List.class);
    assertThat(read.getGeneric(1).getGeneric(0).resolve()).isEqualTo(Integer.class);
  }

  @Test
  @DisplayName("Reads a JavaType with no type arguments as its class")
  void plainJavaType() {
    assertThat(Types.resolvable(types.constructType(String.class)).resolve())
        .isEqualTo(String.class);
  }

  @Test
  @DisplayName("Reads a raw generic JavaType as its class, its arguments unresolved")
  void rawGeneric() {
    ResolvableType read = Types.resolvable(types.constructType(Either.class));

    assertThat(read.resolve()).isEqualTo(Either.class);
    assertThat(read.getGeneric(0).toClass()).isEqualTo(Object.class);
  }

  /** Has the three JavaType methods, so it is read like one; each test sets what they answer. */
  public static final class LookalikeType implements Type {
    private final Class<?> raw;
    private final int count;
    private final Object contained;

    LookalikeType(Class<?> raw, int count, Object contained) {
      this.raw = raw;
      this.count = count;
      this.contained = contained;
    }

    public Class<?> getRawClass() {
      if (raw == Void.class) {
        throw new IllegalStateException("broken");
      }
      return raw;
    }

    public int containedTypeCount() {
      return count;
    }

    public Object containedType(int index) {
      return contained;
    }

    public Object getContentType() {
      return null;
    }
  }

  /** A range of values that compare with their supertypes, the usual Comparable idiom. */
  record Span<T extends Comparable<? super T>>(T lo, T hi) {}

  @Test
  @DisplayName(
      "Reads arguments that are not types as Object, and a count that does not fit as none")
  void oddArguments() {
    ResolvableType notATypeArgument = Types.resolvable(new LookalikeType(List.class, 1, "x"));
    ResolvableType wrongCount = Types.resolvable(new LookalikeType(List.class, 2, String.class));

    assertThat(notATypeArgument.getGeneric(0).resolve()).isEqualTo(Object.class);
    assertThat(wrongCount.resolve()).isEqualTo(List.class);
    assertThat(wrongCount.getGeneric(0).resolve()).isNull();
  }

  @Test
  @DisplayName("Leaves a type unread when reading it fails")
  void failingRead() {
    assertThat(Types.resolvable(new LookalikeType(Void.class, 0, null)))
        .isSameAs(ResolvableType.NONE);
  }

  /** A lookup written once for any entity type, as a generic base controller is. */
  abstract static class Lookup<T> {
    abstract Either<String, List<T>> find();
  }

  static final class IntegerLookup extends Lookup<Integer> {
    @Override
    Either<String, List<Integer>> find() {
      return Either.left("none");
    }
  }

  @Test
  @DisplayName("Makes a type concrete, replacing each variable by what it resolves to")
  void concrete() throws Exception {
    ResolvableType declared =
        ResolvableType.forMethodReturnType(
            Lookup.class.getDeclaredMethod("find"), IntegerLookup.class);

    assertThat(Types.concrete(declared.getGeneric(1)).getTypeName())
        .isEqualTo("java.util.List<java.lang.Integer>");
    assertThat(Types.concrete(ResolvableType.forClass(String[].class)).getTypeName())
        .isEqualTo("java.lang.String[]");
    assertThat(Types.concrete(ResolvableType.forClass(List.class)).getTypeName())
        .isEqualTo("java.util.List<java.lang.Object>");
    assertThat(Types.concrete(ResolvableType.NONE)).isEqualTo(Object.class);
  }

  @Test
  @DisplayName("Ends an F-bounded type variable at its raw class")
  void fBounded() {
    assertThat(Types.concrete(ResolvableType.forClass(Enum.class)).getTypeName())
        .isEqualTo("java.lang.Enum<java.lang.Enum<java.lang.Enum>>");
    assertThat(Names.of(ResolvableType.forClass(Enum.class))).isEqualTo("Enum");
    assertThat(Names.describe(ResolvableType.forClass(Enum.class))).isEqualTo("Enum");
  }

  @Test
  @DisplayName("Ends a variable that names itself through a wildcard")
  void wildcardBound() {
    ResolvableType span = ResolvableType.forClass(Span.class);

    assertThat(Types.concrete(span).getTypeName()).startsWith(Span.class.getName() + "<");
    assertThat(Names.of(span)).isEqualTo("Span");
    assertThat(Names.of(span.getGeneric(0))).startsWith("Comparable");
    assertThat(Names.describe(span.getGeneric(0))).startsWith("Comparable");
  }

  @Test
  @DisplayName("Reads a Jackson array type with its element's type arguments")
  void javaArrayType() {
    JavaType array =
        types.constructArrayType(types.constructCollectionType(List.class, String.class));

    assertThat(Types.concrete(Types.resolvable(array)).getTypeName())
        .isEqualTo("java.util.List<java.lang.String>[]");
  }

  @Test
  @DisplayName("Keeps a generic array component's type arguments")
  void genericArray() {
    ResolvableType listOfStrings = ResolvableType.forClassWithGenerics(List.class, String.class);

    assertThat(Types.concrete(ResolvableType.forArrayComponent(listOfStrings)).getTypeName())
        .isEqualTo("java.util.List<java.lang.String>[]");
  }

  @Test
  @DisplayName("Leaves any other kind of type unread")
  void unknownType() {
    Type stranger = new Type() {};

    assertThat(Types.resolvable(stranger)).isSameAs(ResolvableType.NONE);
  }
}
