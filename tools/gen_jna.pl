#!/usr/bin/perl
# gen_jna.pl - generate the raw JNA layer of swisseph3-java from swephexp.h
#
# usage: tools/gen_jna.pl            (run from the top of the dev tree)
#
# Reads  native/swisseph3/swephexp.h (git submodule, pinned to an SE release)
# Writes src/main/java/ch/astro/swisseph3/SweConst.java     constants
#        src/main/java/ch/astro/swisseph3/internal/SweLib.java  raw interface
#
# Constants are evaluated by the C compiler (cc), so #ifdef branches and
# expressions give the same values as in the compiled library.
# The raw interface contains only the swe_ctx_* functions and the 28
# stateless functions of manual swephprg3 chapter 20.2 (design rule: no
# classic stateful functions).
use strict;
use warnings;
use File::Temp qw(tempdir);
my $HEADER  = 'native/swisseph3/swephexp.h';
my $PKG     = 'ch.astro.swisseph3';
my $OUTDIR  = 'src/main/java/ch/astro/swisseph3';
# manual swephprg3 chapter 20.2: "These 28 functions use no state"
my @STATELESS = qw(
  swe_julday swe_revjul swe_date_conversion swe_utc_time_zone swe_day_of_week
  swe_degnorm swe_radnorm swe_deg_midp swe_rad_midp swe_difdegn swe_difdeg2n
  swe_difrad2n swe_csnorm swe_difcsn swe_difcs2n swe_csroundsec swe_d2l
  swe_cs2timestr swe_cs2lonlatstr swe_cs2degstr swe_cotrans swe_cotrans_sp
  swe_refrac swe_refrac_extended swe_house_name swe_get_ayanamsa_name
  swe_version swe_get_library_path
);
# C parameter type -> Java type in the raw JNA interface
my $ARGTYPE = {
  'double'       => 'double',
  'int'          => 'int',
  'int32'        => 'int',
  'AS_BOOL'      => 'int',
  'CSEC'         => 'int',
  'centisec'     => 'int',
  'char'         => 'byte',
  'double *'     => 'double[]',
  'int *'        => 'int[]',
  'int32 *'      => 'int[]',
  'char *'       => 'byte[]',
  'const char *' => 'String',
  'swe_ctx *'    => 'Pointer',
};
# C return type -> Java type; a returned char * points into a caller buffer
# or into static storage: kept as Pointer, the safe layer reads the buffer
my $RETTYPE = {
  'void'         => 'void',
  'double'       => 'double',
  'int'          => 'int',
  'int32'        => 'int',
  'CSEC'         => 'int',
  'centisec'     => 'int',
  'char *'       => 'Pointer',
  'const char *' => 'Pointer',
  'swe_ctx *'    => 'Pointer',
};
# constants not exported to Java
my $SKIP_CONST = {
  '_SWEPHEXP_INCLUDED' => 1,
  'SE_EPHE_PATH'       => 1,   # platform default path; the binding sets its own
};
exit(main());

sub main {
  -f $HEADER or die "$HEADER not found: run from the top of the dev tree, submodule checked out\n";
  my $text = read_file($HEADER);
  my $version = header_version($text);
  my $protos = parse_prototypes($text);
  my $consts = eval_constants($text);
  write_file("$OUTDIR/SweConst.java", java_constants($consts, $version));
  write_file("$OUTDIR/internal/SweLib.java", java_interface($protos, $version));
  printf "SE %s: %d prototypes, %d in SweLib, %d constants\n",
    $version, scalar(@$protos), scalar(grep { $_->{use} } @$protos), scalar(@$consts);
  return 0;
}

sub read_file {
  my ($path) = @_;
  open(my $fh, '<:raw', $path) or die "$path: $!\n";
  local $/;
  my $s = <$fh>;
  close($fh);
  return $s;
}

sub write_file {
  my ($path, $content) = @_;
  my $dir = $path;
  $dir =~ s{/[^/]+$}{};
  system('mkdir', '-p', $dir) == 0 or die "mkdir $dir failed\n";
  open(my $fh, '>:raw', $path) or die "$path: $!\n";
  print $fh $content;
  close($fh);
  print "wrote $path\n";
}

sub header_version {
  my ($text) = @_;
  # SE_VERSION is defined in sweph.h, next to swephexp.h
  my $sweph = read_file('native/swisseph3/sweph.h');
  $sweph =~ /#\s*define\s+SE_VERSION\s+"([^"]+)"/ or die "SE_VERSION not found in sweph.h\n";
  return $1;
}

sub parse_prototypes {
  my ($text) = @_;
  (my $t = $text) =~ s{/\*.*?\*/}{}gs;
  $t =~ s{//[^\n]*}{}g;
  my $stateless = { map { $_ => 1 } @STATELESS };
  my @protos;
  while ($t =~ /ext_def\s*\(\s*([^)]*?)\s*\)\s*(\w+)\s*\((.*?)\)\s*;/gs) {
    my ($ret, $name, $args) = (norm_type($1), $2, $3);
    my $p = {
      name => $name,
      ret  => $ret,
      args => parse_args($args, $name),
      use  => ($name =~ /^swe_ctx_/ || $stateless->{$name}) ? 1 : 0,
    };
    push(@protos, $p);
  }
  # every stateless name of the manual must exist in the header
  my $have = { map { $_->{name} => 1 } @protos };
  for my $n (@STATELESS) {
    $have->{$n} or die "stateless function $n not in $HEADER\n";
  }
  return \@protos;
}

sub parse_args {
  my ($args, $fname) = @_;
  $args =~ s/\s+/ /g;
  $args =~ s/^ | $//g;
  return [] if $args eq '' || $args eq 'void';
  my @out;
  my $i = 0;
  for my $a (split(/\s*,\s*/, $args)) {
    $i++;
    my ($type, $name);
    if (exists($ARGTYPE->{norm_type($a)})) {
      # unnamed argument, e.g. swe_version(char *)
      ($type, $name) = (norm_type($a), "arg$i");
    } else {
      $a =~ /^(.*?)\s*(\w+)$/ or die "$fname: cannot parse argument '$a'\n";
      ($type, $name) = (norm_type($1), $2);
    }
    push(@out, { type => $type, name => $name });
  }
  return \@out;
}

sub norm_type {
  my ($t) = @_;
  $t =~ s/\s+/ /g;
  $t =~ s/^ | $//g;
  $t =~ s/\s*\*/ */g;
  return $t;
}

sub eval_constants {
  my ($text) = @_;
  my @names;
  my $seen = {};
  while ($text =~ /^[ \t]*#[ \t]*define[ \t]+([A-Za-z_]\w*)([ \t(]|$)/mg) {
    my ($name, $next) = ($1, $2);
    next if $next eq '(';
    next if $SKIP_CONST->{$name} || $seen->{$name}++;
    next unless $name =~ /^(SE|SEFLG|SEMOD|NSE|TJD)_/;
    push(@names, $name);
  }
  my $dir = tempdir(CLEANUP => 1);
  my $c = "#include \"swephexp.h\"\n#include <stdio.h>\n#include <stdlib.h>\n#include <string.h>\n"
    . "static void pl(const char *n, long v) { printf(\"I\\t%s\\t%ld\\n\", n, v); }\n"
    . "static void ps(const char *n, const char *v) { printf(\"S\\t%s\\t%s\\n\", n, v); }\n"
    . "static void pd(const char *n, double v) {\n"
    . "  char b[64]; int p;\n"
    . "  for (p = 1; p <= 17; p++) { snprintf(b, sizeof b, \"%.*g\", p, v); if (strtod(b, NULL) == v) break; }\n"
    . "  printf(\"D\\t%s\\t%s\\n\", n, b);\n"
    . "}\n"
    . "#define P(n) _Generic((n), int: pl, long: pl, double: pd, char *: ps, const char *: ps)(#n, n)\n"
    . "int main(void) {\n";
  $c .= "#ifdef $_\n  P($_);\n#endif\n" for @names;
  $c .= "  return 0;\n}\n";
  write_file("$dir/consts.c", $c);
  my $inc = 'native/swisseph3';
  system('cc', '-std=c11', '-Wall', '-I', $inc, '-o', "$dir/consts", "$dir/consts.c") == 0
    or die "compiling the constant evaluator failed\n";
  my @consts;
  for my $line (`$dir/consts`) {
    chomp($line);
    my ($kind, $name, $value) = split(/\t/, $line, 3);
    push(@consts, { kind => $kind, name => $name, value => $value });
  }
  $? == 0 or die "constant evaluator failed\n";
  return \@consts;
}

sub java_header {
  my ($version) = @_;
  return "/*\n * GENERATED by tools/gen_jna.pl from swephexp.h of Swiss Ephemeris $version.\n"
    . " * Do not edit; run tools/gen_jna.pl again.\n */\n";
}

sub java_constants {
  my ($consts, $version) = @_;
  my $s = java_header($version)
    . "package $PKG;\n\n"
    . "/** Constants of swephexp.h (Swiss Ephemeris $version), names unchanged. */\n"
    . "public final class SweConst {\n"
    . "  private SweConst() {}\n";
  for my $k (@$consts) {
    my ($type, $val);
    if ($k->{kind} eq 'I') {
      my $v = $k->{value};
      if ($v >= -2147483648 && $v <= 2147483647) {
        ($type, $val) = ('int', $v);
      } else {
        ($type, $val) = ('long', "${v}L");
      }
    } elsif ($k->{kind} eq 'D') {
      ($type, $val) = ('double', $k->{value} =~ /[.eEn]/ ? $k->{value} : "$k->{value}.0");
    } else {
      (my $e = $k->{value}) =~ s/(["\\])/\\$1/g;
      ($type, $val) = ('String', "\"$e\"");
    }
    $s .= "  public static final $type $k->{name} = $val;\n";
  }
  $s .= "}\n";
  return $s;
}

sub java_interface {
  my ($protos, $version) = @_;
  my $s = java_header($version)
    . "package $PKG.internal;\n\n"
    . "import com.sun.jna.Library;\n"
    . "import com.sun.jna.Pointer;\n\n"
    . "/**\n"
    . " * Raw JNA mapping of libswe (Swiss Ephemeris $version): the swe_ctx_* functions\n"
    . " * and the 28 stateless functions (manual swephprg3 20.2). Internal: use\n"
    . " * the classes of package $PKG. Buffers: char * = byte[] (in/out),\n"
    . " * const char * = String; a returned char * is a Pointer (read the buffer).\n"
    . " */\n"
    . "public interface SweLib extends Library {\n"
    . "  /** SE_VERSION of the sources this interface was generated from */\n"
    . "  String SE_VERSION = \"$version\";\n";
  for my $p (@$protos) {
    next unless $p->{use};
    my $rt = $RETTYPE->{$p->{ret}};
    defined($rt) or die "$p->{name}: no Java mapping for return type '$p->{ret}'\n";
    my @a;
    my @c;
    for my $a (@{$p->{args}}) {
      my $jt = $ARGTYPE->{$a->{type}};
      defined($jt) or die "$p->{name}: no Java mapping for argument type '$a->{type}'\n";
      push(@a, "$jt $a->{name}");
      push(@c, "$a->{type} $a->{name}");
    }
    my $cproto = "$p->{ret} $p->{name}(" . join(', ', @c) . ")";
    $cproto =~ s/\* /*/g;
    $s .= "  /** C: {\@code $cproto} */\n";
    $s .= "  $rt $p->{name}(" . join(', ', @a) . ");\n";
  }
  $s .= "}\n";
  return $s;
}
