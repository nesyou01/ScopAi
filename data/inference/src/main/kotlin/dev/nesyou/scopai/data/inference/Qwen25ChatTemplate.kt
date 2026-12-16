package dev.nesyou.scopai.data.inference

// The pinned Qwen 2.5 artifact assumes string content in its bundled template.
// LiteRT-LM 0.20 supplies content parts; retain ChatML framing for text-only chat.
internal val qwen25ChatTemplate = """
    {%- for message in messages -%}
        {{- '<|im_start|>' + message['role'] + '\n' -}}
        {%- if message['content'] is string -%}
            {{- message['content'] -}}
        {%- else -%}
            {%- for part in message['content'] -%}
                {%- if part['type'] == 'text' -%}
                    {{- part['text'] -}}
                {%- endif -%}
            {%- endfor -%}
        {%- endif -%}
        {{- '<|im_end|>\n' -}}
    {%- endfor -%}
    {%- if add_generation_prompt -%}
        {{- '<|im_start|>assistant\n' -}}
    {%- endif -%}
""".trimIndent()
