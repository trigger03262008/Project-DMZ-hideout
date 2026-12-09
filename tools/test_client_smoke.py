#!/usr/bin/env python3
import unittest
from verify_client_smoke import evaluate, PASS, FAIL

class CheckpointTest(unittest.TestCase):
    def test_success(self):
        self.assertTrue(evaluate(PASS,0))
    def test_missing(self):
        self.assertFalse(evaluate("BUILD SUCCESSFUL",0))
    def test_nonzero(self):
        self.assertFalse(evaluate(PASS,124))
    def test_failure(self):
        self.assertFalse(evaluate(PASS+"\n"+FAIL,0))

if __name__=="__main__":
    unittest.main()
