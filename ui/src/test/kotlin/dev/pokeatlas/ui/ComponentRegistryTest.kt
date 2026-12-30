package dev.pokeatlas.ui

import dev.pokeatlas.feature.Component
import org.junit.Assert.*
import org.junit.Test

class ComponentRegistryTest {
    @Test fun everyBoundComponentHasARenderer() {
        // JVM 17 exposes the sealed hierarchy without adding kotlin-reflect to the app.
        val types = checkNotNull(Component::class.java.permittedSubclasses)
        assertTrue(types.isNotEmpty())
        for (type in types) assertNotNull(type.name, atlasComponents[type.asSubclass(Component::class.java).kotlin])
    }

    @Test fun duplicateBindingsAreRejected() {
        val builder = ComponentRegistry.Builder()
        builder.register<Component.Brand> {}
        assertThrows(IllegalStateException::class.java) { builder.register<Component.Brand> {} }
    }

    @Test fun buildingARegistryTakesASnapshot() {
        val builder = ComponentRegistry.Builder()
        val empty = builder.build()
        builder.register<Component.Intro> {}
        assertNull(empty[Component.Intro::class])
        assertNotNull(builder.build()[Component.Intro::class])
    }
}
