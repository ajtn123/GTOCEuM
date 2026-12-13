# SPDX-License-Identifier: MIT
import unittest

from java_structure import Source


class StatementScopes(unittest.TestCase):
    def test_independent_recipe_groups(self):
        code = """class Loader {
            void init() {
                { recipe("first").save(); }
                { missing().save(); recipe("third").save(); }
                while (enabled) { next(); }
            }
        }"""
        source = Source(code)
        pos = code.index('missing')
        (start, end), scope = source.chain(pos)[-1]
        self.assertEqual(code[start:end], 'missing().save();')
        self.assertEqual(len(source.statements(*scope)), 2)
        self.assertEqual(source.innermost(pos), (start, end))

    def test_array_initializer_stays_with_its_declaration(self):
        code = 'void init() { { var parts = new Item[] { missing, item }; use(parts); } }'
        start, end = Source(code).innermost(code.index('missing'))
        self.assertEqual(code[start:end], 'var parts = new Item[] { missing, item };')


if __name__ == '__main__':
    unittest.main()
