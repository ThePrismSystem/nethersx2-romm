// SPDX-License-Identifier: GPL-2.0-or-later

package io.github.theprismsystem.nethersx2.romm

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.loader.ResourcesLoader

/** [base] with the part's resources, and with its class loader for the views in their layouts. */
internal class PartContext(base: Context, private val loader: ResourcesLoader) : ContextWrapper(base) {
    init {
        base.resources.addLoaders(loader)
    }

    override fun getClassLoader(): ClassLoader = ViewClasses

    /** AppCompat makes one for its night mode. */
    override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
        PartContext(super.createConfigurationContext(overrideConfiguration), loader)
}

/**
 * Finds the part's classes by name. Android's layout inflater keeps the views of all screens by their
 * names, and uses one if its loader is the context's or a parent of that. The part's own loader has
 * NetherSX2's as its parent, and both have the same names for AndroidX's views.
 */
private object ViewClasses : ClassLoader(Context::class.java.classLoader) {
    override fun findClass(name: String): Class<*> = checkNotNull(PartContext::class.java.classLoader).loadClass(name)
}
