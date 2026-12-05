package io.legado.neo.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import io.legado.neo.R

/** 尚未迁移的一级页面占位，避免导航断开。 */
class PlaceholderFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_placeholder, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val label = arguments?.getString(ARG_LABEL).orEmpty()
        view.findViewById<TextView>(R.id.placeholder_text).text =
            getString(R.string.placeholder_developing, label)
    }

    companion object {
        private const val ARG_LABEL = "label"

        fun newInstance(label: String): PlaceholderFragment =
            PlaceholderFragment().apply {
                arguments = Bundle().apply { putString(ARG_LABEL, label) }
            }
    }
}
